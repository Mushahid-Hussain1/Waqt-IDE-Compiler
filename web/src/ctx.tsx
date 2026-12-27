import { createContext, useContext } from 'react';
import type { CompileResult, Focus, GrammarModel, Knobs, Meta } from './types';
import type { EditorHandle } from './components/CodeEditor';

export type InspectorTab = 'tokens' | 'parser' | 'tree' | 'semantic' | 'code' | 'run' | 'timetable' | 'grammar' | 'lab' | 'sdd' | 'analyzer' | 'tests';

export interface AppState {
  result: CompileResult | null; resultVersion: number; meta: Meta | null; knobs: Knobs; focus: Focus | null;
  /** parser step shown by the Parser and Tree tabs (0 = nothing yet, steps.length = finished) */
  pstep: number; setPstep(n: number): void;
  /** VM step shown by the VM tab */
  vstep: number; setVstep(n: number): void;
  setFocus(f: Focus | null): void;
  /** click on a line in any view: highlight it everywhere and jump to it in the editor */
  gotoLine(line: number, from: string, start?: number, end?: number): void;
  gotoRange(start: number, end: number, line: number, from: string): void;
  editor: React.RefObject<EditorHandle>;
  setTab(t: InspectorTab): void; tab: InspectorTab;
  openText(name: string, text: string): void;
  toast(msg: string): void;
  grammarOverride: GrammarModel | null;
  treeAst: boolean; setTreeAst(b: boolean): void;
  theme: 'light' | 'dark' | 'projector';
}
export const AppCtx = createContext<AppState>(null as unknown as AppState);
export const useApp = () => useContext(AppCtx);
