(() => {
  const query = new URLSearchParams(window.location.search);
  const fragment = new URLSearchParams(window.location.hash.substring(1));
  const value = (key) => fragment.get(key) || query.get(key);
  const state = value("state");
  const status = document.querySelector("[data-auth-status]");
  let targetOrigin = window.location.origin;
  try {
    if (state?.startsWith("{")) {
      const origin = new URL(JSON.parse(state).origin);
      const local = origin.hostname === "localhost" || origin.hostname.endsWith(".localhost");
      const production = origin.hostname === "ellifo.com" || origin.hostname.endsWith(".ellifo.com");
      if ((!local || !["http:", "https:"].includes(origin.protocol))
          && (!production || origin.protocol !== "https:")) throw new Error("Invalid sign-in origin");
      targetOrigin = origin.origin;
    }
    const message = {
      type: "ellifo-google-auth",
      state,
      idToken: value("id_token"),
      accessToken: value("access_token"),
      error: value("error"),
    };
    // Remove tokens from the popup's visible URL/history before returning them.
    window.history.replaceState(null, "", window.location.pathname);
    if (!window.opener || !state) throw new Error("Sign-in window is unavailable");
    window.opener.postMessage(message, targetOrigin);
    if (status) status.textContent = message.error
      ? "Google sign-in was not completed. Return to the sign-in window."
      : "Returning to Ellifo…";
    window.close();
  } catch (_) {
    window.history.replaceState(null, "", window.location.pathname);
    if (status) status.textContent = "Could not complete Google sign-in. Close this window and try again from Ellifo.";
  }
})();
