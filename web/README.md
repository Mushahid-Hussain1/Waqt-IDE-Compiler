# Waqt IDE (React + TypeScript + Monaco)

The browser front end of Waqt. It contains **no compiler logic**: every token, error, tree, instruction and output
comes from the Java backend (`waqt.web.Api`). The only logic in the browser is cosmetic: a small Monarch
tokenizer that colours text instantly while you type (compiling happens on Run; Auto-run is an opt-in switch) (its output is tested against the Java lexer).

    npm install
    npm run build        # tsc --noEmit + vite build -> web/dist
    # then, in the project root:
    ./build.sh --ui      # copies web/dist to webui-dist/ and packs it into Waqt.jar

Development with hot reload (backend in a second terminal: `java -jar Waqt.jar --web --no-browser --port 8765`):

    npm run dev          # http://localhost:5173 , /api is proxied to 127.0.0.1:8765

Layout: `src/monaco/setup.ts` (language, tokenizer, themes, hover, hints), `src/components` (editor, chrome, panels, sidebar),
`src/views` (one file per inspector view), `src/App.tsx` (state, compile loop, shortcuts), `src/api.ts` (the only place that talks to Java).
