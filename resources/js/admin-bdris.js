// Live BDRIS captcha refresh for the operator lookup (/admin/bdris).
//
// The refresh button posts over AJAX and swaps just the captcha image and
// its hidden token/de-text, so an unreadable captcha never costs a page
// reload or the typed UBRN/date. Without JavaScript the same button posts
// the form and the server re-renders the page with a fresh captcha.
const lookupForm = document.querySelector('form[data-admin-bdris-lookup]');

if (lookupForm) {
  const errorsBox = document.getElementById('admin-bdris-errors');
  const captchaImg = document.getElementById('admin-bdris-captcha-img');
  const refreshButton = lookupForm.querySelector('[data-captcha-refresh]');

  const showErrors = (errors) => {
    if (!errorsBox) return;
    errorsBox.textContent = errors.join(' ');
    errorsBox.hidden = false;
  };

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
          if (captchaImg) captchaImg.src = data.captcha.captcha_data_uri;
          const tokenInput = lookupForm.querySelector('input[name=server_token]');
          const deTextInput = lookupForm.querySelector('input[name=captcha_de_text]');
          const captchaInput = lookupForm.querySelector('input[name=captcha]');
          if (tokenInput) tokenInput.value = data.captcha.token;
          if (deTextInput) deTextInput.value = data.captcha.captcha_de_text;
          if (captchaInput) {
            captchaInput.value = '';
            captchaInput.focus();
          }
          if (errorsBox) {
            errorsBox.hidden = true;
            errorsBox.textContent = '';
          }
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
