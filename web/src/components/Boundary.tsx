import { Component, type ReactNode } from 'react';

/** one broken view must never blank the whole IDE */
export class Boundary extends Component<{ children: ReactNode; name: string; resetKey?: unknown }, { error: string | null; key: unknown }> {
  state = { error: null as string | null, key: this.props.resetKey };
  static getDerivedStateFromError(e: unknown) { return { error: e instanceof Error ? e.message : String(e) }; }
  static getDerivedStateFromProps(p: { resetKey?: unknown }, s: { key: unknown }) { return p.resetKey !== s.key ? { error: null, key: p.resetKey } : null; }
  componentDidCatch(e: unknown) { console.error('view crashed:', this.props.name, e); }
  render() {
    if (this.state.error) return <div className="view"><div className="card err"><b>The {this.props.name} view hit a problem.</b><div className="mono" style={{ marginTop: 6 }}>{this.state.error}</div><div className="muted" style={{ marginTop: 6 }}>The rest of the IDE keeps working. Change the program or switch views to continue.</div></div></div>;
    return this.props.children;
  }
}
