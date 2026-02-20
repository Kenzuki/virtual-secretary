import React from 'react';

interface Props {
  children: React.ReactNode;
  variant?: 'app' | 'page';
}

interface State {
  hasError: boolean;
  error: Error | null;
}

export class ErrorBoundary extends React.Component<Props, State> {
  constructor(props: Props) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    console.error('[ErrorBoundary] Uncaught error:', error, info.componentStack);
  }

  render() {
    if (!this.state.hasError) {
      return this.props.children;
    }

    const { variant = 'app' } = this.props;
    const message = this.state.error?.message ?? 'An unexpected error occurred';

    if (variant === 'page') {
      return (
        <div className="flex flex-col items-center justify-center py-16 text-center">
          <p className="text-destructive text-lg font-semibold">Something went wrong</p>
          <p className="mt-2 text-sm text-muted-foreground">{message}</p>
          <button
            onClick={() => this.setState({ hasError: false, error: null })}
            className="mt-6 rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground transition-colors hover:bg-primary/90"
          >
            Try again
          </button>
        </div>
      );
    }

    return (
      <div className="flex h-screen flex-col items-center justify-center text-center">
        <p className="text-destructive text-xl font-semibold">Something went wrong</p>
        <p className="mt-2 text-sm text-muted-foreground">{message}</p>
        <button
          onClick={() => window.location.reload()}
          className="mt-6 rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Reload page
        </button>
      </div>
    );
  }
}
