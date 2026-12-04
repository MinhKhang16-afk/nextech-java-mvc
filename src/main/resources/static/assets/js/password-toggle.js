/*
 * Accessible show/hide controls for password inputs.
 * Only changes the input type in the browser; form submission and validation stay unchanged.
 */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("input[data-password-toggle]").forEach((input) => {
    const wrapper = input.closest(".password-input-wrap");
    const button = wrapper?.querySelector("[data-password-toggle-button]");
    if (!button) return;

    const eyeOpen = button.querySelector("[data-eye-open]");
    const eyeClosed = button.querySelector("[data-eye-closed]");

    button.addEventListener("click", () => {
      const shouldShow = input.type === "password";
      input.type = shouldShow ? "text" : "password";
      button.setAttribute("aria-pressed", String(shouldShow));
      button.setAttribute("aria-label", shouldShow ? "Ẩn mật khẩu" : "Hiển thị mật khẩu");
      button.title = shouldShow ? "Ẩn mật khẩu" : "Hiển thị mật khẩu";

      if (eyeOpen) eyeOpen.hidden = shouldShow;
      if (eyeClosed) eyeClosed.hidden = !shouldShow;

      input.focus();
    });
  });
});
