// Monaco code editors for player scripts, with autocomplete for the game API (js/cyc-api.d.ts).
// Monaco comes from the webjar in web/pom.xml: keep the version here in step with it.
// absolute URL: the web worker cannot resolve a relative path
var CYC_MONACO_VS = new URL("webjars/monaco-editor/0.52.2/min/vs", document.baseURI).href;

/** Turns each <pre id="..."> into an editor that starts with the pre's text. Calls onReady(editors) in the same order. */
function createCodeEditors(ids, readOnly, onReady) {
	require.config({ paths: { vs: CYC_MONACO_VS } });
	require(["vs/editor/editor.main"], function () {
		var js = monaco.languages.typescript.javascriptDefaults;
		var ts = monaco.languages.typescript;
		// no DOM lib: scripts run in the game engine, not in a browser
		js.setCompilerOptions({ target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext, lib: ["es2022"], allowNonTsExtensions: true });
		fetch("js/cyc-api.d.ts").then(function (r) { return r.text(); }).then(function (d) { js.addExtraLib(d, "ts:cyc-api.d.ts"); });

		var editors = ids.map(function (id) {
			var pre = document.getElementById(id);
			var div = document.createElement("div");
			div.id = id;
			pre.replaceWith(div);
			return monaco.editor.create(div, {
				// a .js name, or TypeScript ignores JSDoc types like /** @type {Hooks} */
				model: monaco.editor.createModel(pre.textContent, "javascript", monaco.Uri.parse("file:///" + id + ".js")),
				theme: "vs-dark",
				readOnly: readOnly,
				automaticLayout: true,
				minimap: { enabled: false },
				scrollBeyondLastLine: false,
				fontSize: 13
			});
		});
		if (onReady) onReady(editors);
	});
}
