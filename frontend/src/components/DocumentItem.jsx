import { useState } from 'react';

const STATUS = {
  PROCESSING: { label: 'Processing', className: 'text-amber-800' },
  READY: { label: 'Ready', className: 'text-teal-800' },
  FAILED: { label: 'Failed', className: 'font-medium text-red-700' },
};

function formatSize(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

export default function DocumentItem({ document, onDelete }) {
  const [step, setStep] = useState('idle'); // idle, confirming, deleting
  const [error, setError] = useState(null);
  const { filename, sizeBytes, status, errorMessage, createdAt } = document;

  async function confirmDelete() {
    setStep('deleting');
    setError(null);
    try {
      await onDelete(document.id);
    } catch (failure) {
      setError(failure.message);
      setStep('idle');
    }
  }

  return (
    <li className="px-4 py-3">
      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2">
        <div className="min-w-0 flex-1 basis-56">
          <p className="font-medium break-words">{filename}</p>
          <p className="text-sm text-slate-600">
            {formatSize(sizeBytes)}, added {new Date(createdAt).toLocaleString()}
          </p>
        </div>
        <span className={STATUS[status].className}>{STATUS[status].label}</span>
        {step === 'idle' ? (
          <button
            type="button"
            onClick={() => setStep('confirming')}
            disabled={status === 'PROCESSING'}
            aria-label={`Delete ${filename}`}
            className="text-red-700 underline disabled:text-slate-500 disabled:no-underline"
          >
            Delete
          </button>
        ) : (
          <div className="flex items-center gap-4" role="group" aria-label={`Delete ${filename}?`}>
            <button
              type="button"
              onClick={confirmDelete}
              disabled={step === 'deleting'}
              className="rounded-md bg-red-700 px-3 py-1 text-white hover:bg-red-800 disabled:opacity-60"
            >
              {step === 'deleting' ? 'Deleting…' : 'Delete permanently'}
            </button>
            <button
              type="button"
              onClick={() => setStep('idle')}
              disabled={step === 'deleting'}
              className="underline"
            >
              Cancel
            </button>
          </div>
        )}
      </div>
      {errorMessage && <p className="mt-1 text-sm text-red-700">{errorMessage}</p>}
      {error && (
        <p role="alert" className="mt-1 text-sm text-red-700">
          {error}
        </p>
      )}
    </li>
  );
}
