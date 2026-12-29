(() => {
  if (window.__nagiDocsTitle) return;
  window.__nagiDocsTitle = true;
  // Google editors stack a title label over an input whose text is hidden only by
  // matching the light header color. Algorithmic darkening lightens that text, so
  // the title appears twice. Transparent text stays hidden in either theme, and
  // the focused input keeps the site's own editing color.
  const sheet = new CSSStyleSheet();
  sheet.replaceSync('.docs-title-input:not(:focus) { color: transparent !important; }');
  document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet];
})();
