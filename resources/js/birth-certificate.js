// Live BDRIS lookup for the auto certificate flow.
//
// The lookup form posts over AJAX: on success the record (kept server-side
// in the session, so a refresh restores the prefilled form) fills the
// certificate fields in place; on failure the errors show inline and the
// single-use captcha is swapped for a fresh one from the JSON response.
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
}
