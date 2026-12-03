import React, { Component, Suspense, type ErrorInfo, type ReactNode } from 'react';

type Props = { children: ReactNode };
type State = { failed: boolean };

class SellerChunkErrorBoundary extends Component<Props, State> {
  state: State = { failed: false };
  static getDerivedStateFromError(): State { return { failed: true }; }
  componentDidCatch(error: Error, _info: ErrorInfo) { console.error('Seller workspace failed to load:', error); }
  render() {
    if (this.state.failed) return (
      <section role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-900">
        <h2 className="font-bold">This seller section could not be loaded</h2>
        <p className="mt-1 text-xs">Check your connection and reload the portal to retry loading this section. Your saved seller data is not changed by this error.</p>
        <button type="button" onClick={() => window.location.reload()} className="mt-3 min-h-11 rounded-xl bg-rose-800 px-4 py-2 text-xs font-bold text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-700 focus-visible:ring-offset-2">Reload seller portal</button>
      </section>
    );
    return this.props.children;
  }
}

const SellerWorkspaceLoading: React.FC = () => <div role="status" aria-live="polite" className="rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600">Loading seller workspace…</div>;

export const SellerWorkspaceLoader: React.FC<Props> = ({ children }) => (
  <SellerChunkErrorBoundary><Suspense fallback={<SellerWorkspaceLoading />}>{children}</Suspense></SellerChunkErrorBoundary>
);
