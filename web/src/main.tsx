import { Component, StrictMode, type ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';
import { App } from './App';

/** last line of defence: if anything still breaks while the page starts, show a way out instead of a white page */
class Root extends Component<{ children: ReactNode }, { error: string | null }> {
  state = { error: null as string | null };
  static getDerivedStateFromError(e: unknown) { return { error: String(e) }; }
  reset = () => { try { Object.keys(localStorage).filter(k => k.startsWith('waqt.')).forEach(k => localStorage.removeItem(k)); } catch { /* storage unavailable */ } location.reload(); };
  render() {
    if (!this.state.error) return this.props.children;
    return (
      <div style={{ maxWidth: 560, margin: '12vh auto', padding: 24, fontFamily: 'system-ui, sans-serif' }}>
        <h2>The IDE could not start</h2>
        <p>Something in the saved settings may be damaged. Resetting them keeps nothing from the old session but always works.</p>
        <p style={{ fontFamily: 'monospace', fontSize: 12, opacity: .7 }}>{this.state.error}</p>
        <button onClick={this.reset} style={{ padding: '8px 14px', fontSize: 14 }}>Reset saved settings and reload</button>
      </div>
    );
  }
}

createRoot(document.getElementById('root')!).render(<StrictMode><Root><App /></Root></StrictMode>);
