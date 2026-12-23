import useSystemHealth from '../hooks/useSystemHealth.js';

const SERVICES = [
  { key: 'backend', label: 'Application server' },
  { key: 'database', label: 'Database' },
  { key: 'ragService', label: 'Document assistant' },
];

export default function StatusPage() {
  const { status, health, error, refresh } = useSystemHealth();

  return (
    <section className="max-w-xl">
      <h1 className="text-2xl font-semibold">System status</h1>

      <div className="mt-6" aria-live="polite">
        {status === 'loading' && <p className="text-slate-600">Checking services…</p>}
        {status === 'error' && (
          <p role="alert" className="rounded-md bg-red-50 px-4 py-3 text-red-800">
            {error.message}
          </p>
        )}
        {status === 'ready' && (
          <ul className="divide-y divide-slate-200 rounded-md border border-slate-200 bg-white">
            {SERVICES.map(({ key, label }) => (
              <li key={key} className="flex items-center justify-between px-4 py-3">
                <span>{label}</span>
                <span className={health[key] ? 'text-teal-800' : 'font-medium text-red-700'}>
                  {health[key] ? 'Running' : 'Unavailable'}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <button
        type="button"
        onClick={refresh}
        disabled={status === 'loading'}
        className="mt-4 rounded-md bg-teal-800 px-4 py-2 text-white hover:bg-teal-900 disabled:opacity-60"
      >
        Check again
      </button>
    </section>
  );
}
