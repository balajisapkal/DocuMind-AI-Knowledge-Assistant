import { useRef, useState } from 'react';

const MAX_BYTES = 10 * 1024 * 1024;

/** Quick answers for obvious mistakes; the backend checks again. */
function findProblem(file) {
  if (!/\.(pdf|txt)$/i.test(file.name)) return 'Only PDF and TXT files are supported.';
  if (file.size === 0) return 'The file is empty.';
  if (file.size > MAX_BYTES) return 'The file is too large. The limit is 10 MB.';
  return null;
}

export default function UploadForm({ onUpload }) {
  const inputRef = useRef(null);
  const [uploading, setUploading] = useState(null);
  const [error, setError] = useState(null);

  async function handleChange(event) {
    const file = event.target.files[0];
    // Allows choosing the same file again after a failure.
    event.target.value = '';
    if (!file) return;

    const problem = findProblem(file);
    setError(problem);
    if (problem) return;

    setUploading(file.name);
    try {
      await onUpload(file);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setUploading(null);
    }
  }

  return (
    <div>
      <div className="flex flex-wrap items-center gap-4">
        <button
          type="button"
          onClick={() => inputRef.current.click()}
          disabled={Boolean(uploading)}
          className="rounded-md bg-teal-800 px-4 py-2 text-white hover:bg-teal-900 disabled:opacity-60"
        >
          Upload document
        </button>
        <input
          ref={inputRef}
          type="file"
          accept=".pdf,.txt"
          onChange={handleChange}
          aria-label="Choose a document"
          className="hidden"
        />
        <p className="text-slate-600" role="status">
          {uploading ? `Uploading ${uploading}…` : 'PDF or TXT, up to 10 MB'}
        </p>
      </div>
      {error && (
        <p role="alert" className="mt-4 rounded-md bg-red-50 px-4 py-3 text-red-800">
          {error}
        </p>
      )}
    </div>
  );
}
