import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';
import { tenantsApi } from '@/api/endpoints/tenants';

/**
 * Login page - API key authentication
 */
export const LoginPage = () => {
  const [apiKey, setApiKey] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();
  const { setApiKey: saveApiKey, setTenantId } = useAuthStore();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      // Save API key to localStorage first
      localStorage.setItem('apiKey', apiKey);

      // Validate by fetching tenant info
      const tenant = await tenantsApi.getCurrent();

      // Save to store
      saveApiKey(apiKey);
      setTenantId(tenant.id);

      // Redirect to dashboard
      navigate('/dashboard');
    } catch (err) {
      setError('Invalid API key. Please check and try again.');
      localStorage.removeItem('apiKey');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-background">
      <div className="w-full max-w-md space-y-8 rounded-lg border border-border bg-card p-8 shadow-lg">
        <div className="text-center">
          <h1 className="text-3xl font-bold text-primary">Virtual Secretary</h1>
          <p className="mt-2 text-sm text-muted-foreground">Admin Panel</p>
        </div>

        <form onSubmit={handleSubmit} className="mt-8 space-y-6">
          <div>
            <label htmlFor="apiKey" className="block text-sm font-medium text-foreground">
              API Key
            </label>
            <input
              id="apiKey"
              type="password"
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
              placeholder="sk_..."
              required
              className="mt-1 block w-full rounded-md border border-input bg-background px-3 py-2 text-foreground placeholder-muted-foreground focus:border-ring focus:outline-none focus:ring-1 focus:ring-ring"
            />
          </div>

          {error && (
            <div className="rounded-md bg-destructive/10 p-3 text-sm text-destructive">
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-md bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground transition-colors hover:bg-primary/90 disabled:opacity-50"
          >
            {loading ? 'Authenticating...' : 'Login'}
          </button>
        </form>

        <div className="mt-4 text-center text-xs text-muted-foreground">
          <p>For demo purposes, use: sk_demo_12345</p>
        </div>
      </div>
    </div>
  );
};
