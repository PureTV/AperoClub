window.SoloUI = {
  update(state) {
    if (typeof window._legacyHandleSoloState === "function") {
      window._legacyHandleSoloState(state);
    }
  }
};
