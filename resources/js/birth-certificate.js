// Live BDRIS lookup for the auto certificate flow.
//
// The lookup form posts over AJAX: on success the record (kept server-side
// in the session, so a refresh restores the prefilled form) fills the
// certificate fields in place; on failure the errors show inline and the
// single-use captcha is swapped for a fresh one from the JSON response.
// The refresh button swaps just the captcha the same way, without a reload.
// Without JavaScript the same form posts normally and the server renders
// the prefilled form after the redirect.
const lookupForm = document.querySelector('form[data-birth-lookup]');

if (lookupForm) {
  const errorsBox = document.getElementById('lookup-errors');
  const lookupCard = document.getElementById('lookup-card');
  const formWrap = document.getElementById('certificate-form-wrap');
  const captchaImg = document.getElementById('bdris-captcha-img');

  const setBusy = (busy) => {
    // The submit button is Alpine-bound; release it when the round trip ends.
    if (window.Alpine) {
      const data = window.Alpine.$data(lookupForm);
      if (data) data.busy = busy;
    }
  };

  const showErrors = (errors) => {
    if (!errorsBox) return;
    errorsBox.textContent = errors.join(' ');
    errorsBox.hidden = false;
  };

  const swapCaptcha = (captcha) => {
    if (!captcha) return;
    if (captchaImg) {
      captchaImg.src = captcha.captcha_data_uri;
    }
    const tokenInput = lookupForm.querySelector('input[name=server_token]');
    const deTextInput = lookupForm.querySelector('input[name=captcha_de_text]');
    const captchaInput = lookupForm.querySelector('input[name=captcha]');
    if (tokenInput) tokenInput.value = captcha.token;
    if (deTextInput) deTextInput.value = captcha.captcha_de_text;
    if (captchaInput) captchaInput.value = '';
  };

  const fillValues = (values) => {
    if (!formWrap) return;
    for (const [name, value] of Object.entries(values)) {
      const el = formWrap.querySelector('[name="' + name + '"]');
      if (el) {
        el.value = value;
        el.dispatchEvent(new Event('input', { bubbles: true }));
        el.dispatchEvent(new Event('change', { bubbles: true }));
      }
    }
  };

  lookupForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
      const res = await fetch(lookupForm.action, {
        method: 'POST',
        body: new FormData(lookupForm),
        credentials: 'same-origin',
        headers: { 'X-Requested-With': 'XMLHttpRequest', 'Accept': 'application/json' },
      });
      const data = await res.json();
      if (data.ok) {
        fillValues(data.values || {});
        if (errorsBox) {
          errorsBox.hidden = true;
          errorsBox.textContent = '';
        }
        if (lookupCard) lookupCard.hidden = true;
        if (formWrap) {
          formWrap.hidden = false;
          formWrap.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
      } else {
        showErrors(
          Array.isArray(data.errors) && data.errors.length
            ? data.errors
            : ['জন্ম তথ্য পাওয়া যায়নি — আবার চেষ্টা করুন।'],
        );
        swapCaptcha(data.captcha);
      }
    } catch (e) {
      showErrors(['সংযোগে সমস্যা হয়েছে — আবার চেষ্টা করুন।']);
    } finally {
      setBusy(false);
    }
  });

  // Refresh only the captcha image (plus its hidden token/de-text) over
  // AJAX, so an unreadable captcha never costs a page reload or the typed
  // UBRN/date. Without JavaScript the same button posts the form and the
  // server re-renders the lookup step with a fresh captcha.
  const refreshButton = lookupForm.querySelector('[data-captcha-refresh]');
  if (refreshButton) {
    refreshButton.addEventListener('click', async (event) => {
      event.preventDefault();
      if (refreshButton.disabled) return;
      refreshButton.disabled = true;
      try {
        const body = new FormData(lookupForm);
        body.set('do', 'refresh_captcha');
        const res = await fetch(lookupForm.action, {
          method: 'POST',
          body,
          credentials: 'same-origin',
          headers: { 'X-Requested-With': 'XMLHttpRequest', 'Accept': 'application/json' },
        });
        const data = await res.json();
        if (data.captcha) {
          swapCaptcha(data.captcha);
          if (errorsBox) {
            errorsBox.hidden = true;
            errorsBox.textContent = '';
          }
          const captchaInput = lookupForm.querySelector('input[name=captcha]');
          if (captchaInput) captchaInput.focus();
        } else {
          showErrors(
            Array.isArray(data.errors) && data.errors.length
              ? data.errors
              : ['ক্যাপচা আনা যায়নি — আবার চেষ্টা করুন।'],
          );
        }
      } catch (e) {
        showErrors(['সংযোগে সমস্যা হয়েছে — আবার চেষ্টা করুন।']);
      } finally {
        refreshButton.disabled = false;
      }
    });
  }
}

// District → country: typing a recognised Bangladesh district in any
// district field pre-fills the (English) country field while it is empty.
// The server does the same at prefill time; this keeps the form live.
const BD_DISTRICTS_EN = new Set([
  'bagerhat', 'bandarban', 'barguna', 'barishal', 'bhola', 'bogura', 'brahmanbaria',
  'chandpur', 'chapainawabganj', 'chattogram', 'chuadanga', "cox's bazar", 'cumilla',
  'dhaka', 'dinajpur', 'faridpur', 'feni', 'gaibandha', 'gazipur', 'gopalganj',
  'habiganj', 'jamalpur', 'jashore', 'jhalokati', 'jhenaidah', 'joypurhat',
  'khagrachari', 'khulna', 'kishoreganj', 'kurigram', 'kushtia', 'lakshmipur',
  'lalmonirhat', 'madaripur', 'magura', 'manikganj', 'meherpur', 'moulvibazar',
  'munshiganj', 'mymensingh', 'naogaon', 'narail', 'narayanganj', 'narsingdi',
  'natore', 'netrokona', 'nilphamari', 'noakhali', 'pabna', 'panchagarh',
  'patuakhali', 'pirojpur', 'rajbari', 'rajshahi', 'rangamati', 'rangpur',
  'satkhira', 'shariatpur', 'sherpur', 'sirajganj', 'sunamganj', 'sylhet',
  'tangail', 'thakurgaon',
  // Older/alternate spellings of the same districts.
  'barisal', 'chittagong', 'comilla', 'jessore', 'coxs bazar',
]);
const BD_DISTRICTS_BN = new Set([
  'বাগেরহাট', 'বান্দরবান', 'বরগুনা', 'বরিশাল', 'ভোলা', 'বগুড়া', 'ব্রাহ্মণবাড়িয়া',
  'চাঁদপুর', 'চাঁপাইনবাবগঞ্জ', 'চট্টগ্রাম', 'চুয়াডাঙ্গা', 'কক্সবাজার', 'কুমিল্লা',
  'ঢাকা', 'দিনাজপুর', 'ফরিদপুর', 'ফেনী', 'গাইবান্ধা', 'গাজীপুর', 'গোপালগঞ্জ',
  'হবিগঞ্জ', 'জামালপুর', 'যশোর', 'ঝালকাঠি', 'ঝিনাইদহ', 'জয়পুরহাট',
  'খাগড়াছড়ি', 'খুলনা', 'কিশোরগঞ্জ', 'কুড়িগ্রাম', 'কুষ্টিয়া', 'লক্ষ্মীপুর',
  'লালমনিরহাট', 'মাদারীপুর', 'মাগুরা', 'মানিকগঞ্জ', 'মেহেরপুর', 'মৌলভীবাজার',
  'মুন্সীগঞ্জ', 'ময়মনসিংহ', 'নওগাঁ', 'নড়াইল', 'নারায়ণগঞ্জ', 'নরসিংদী',
  'নাটোর', 'নেত্রকোনা', 'নীলফামারী', 'নোয়াখালী', 'পাবনা', 'পঞ্চগড়',
  'পটুয়াখালী', 'পিরোজপুর', 'রাজবাড়ী', 'রাজশাহী', 'রাঙ্গামাটি', 'রংপুর',
  'সাতক্ষীরা', 'শরীয়তপুর', 'শেরপুর', 'সিরাজগঞ্জ', 'সুনামগঞ্জ', 'সিলেট',
  'টাঙ্গাইল', 'ঠাকুরগাঁও',
]);

// Upazila → its office: typing the upazila fills the (English) upazila
// office field while that field is still empty.
const upazilaInput = document.querySelector('input[name=upazila_en]');
const upazilaOfficeInput = document.querySelector('input[name=upazila_office_en]');
if (upazilaInput && upazilaOfficeInput) {
  upazilaInput.addEventListener('input', () => {
    if (upazilaOfficeInput.value.trim() === '') {
      upazilaOfficeInput.value = upazilaInput.value;
      upazilaOfficeInput.dispatchEvent(new Event('input', { bubbles: true }));
    }
  });
}

const countryEnInput = document.querySelector('input[name=country_en]');
if (countryEnInput) {
  document
    .querySelectorAll('input[name=district_en], input[name=district_bn], input[name=district_office_en]')
    .forEach((el) => {
      el.addEventListener('input', () => {
        if (countryEnInput.value.trim() !== '') return;
        const value = el.value.trim();
        const known = el.name === 'district_bn'
          ? BD_DISTRICTS_BN.has(value)
          : BD_DISTRICTS_EN.has(value.toLowerCase());
        if (known) {
          countryEnInput.value = 'Bangladesh';
          countryEnInput.dispatchEvent(new Event('input', { bubbles: true }));
        }
      });
    });
}

// Abandon the fetched record and start a fresh lookup: the server cleared
// the session record, and the JSON answer carries blank form values plus
// a fresh captcha. Without JavaScript the same form posts normally and
// the server re-renders with a fresh lookup step.
const resetForm = document.querySelector('form[data-birth-reset]');
if (resetForm) {
  const resetErrorsBox = document.getElementById('lookup-errors');
  const resetLookupCard = document.getElementById('lookup-card');
  const resetFormWrap = document.getElementById('certificate-form-wrap');
  const resetCaptchaImg = document.getElementById('bdris-captcha-img');

  resetForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
      const res = await fetch(resetForm.action, {
        method: 'POST',
        body: new FormData(resetForm),
        credentials: 'same-origin',
        headers: { 'X-Requested-With': 'XMLHttpRequest', 'Accept': 'application/json' },
      });
      const data = await res.json();
      if (data.reset) {
        if (resetFormWrap) {
          for (const [name, value] of Object.entries(data.values || {})) {
            const el = resetFormWrap.querySelector('[name="' + name + '"]');
            if (el) {
              el.value = value;
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
            }
          }
          resetFormWrap.hidden = true;
        }
        if (resetErrorsBox) {
          resetErrorsBox.hidden = true;
          resetErrorsBox.textContent = '';
        }
        if (data.captcha) {
          if (resetCaptchaImg) {
            resetCaptchaImg.src = data.captcha.captcha_data_uri;
          }
          const tokenInput = document.querySelector('input[name=server_token]');
          const deTextInput = document.querySelector('input[name=captcha_de_text]');
          const captchaInput = document.querySelector('input[name=captcha]');
          if (tokenInput) tokenInput.value = data.captcha.token;
          if (deTextInput) deTextInput.value = data.captcha.captcha_de_text;
          if (captchaInput) captchaInput.value = '';
        }
        if (resetLookupCard) {
          resetLookupCard.hidden = false;
          resetLookupCard.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
      }
    } catch (e) {
      // Fall back to the plain post: the server-side reset still applies.
      resetForm.submit();
    }
  });
}
