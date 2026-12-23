import { useId } from 'react';

export default function FormField({ label, hint, error, ...inputProps }) {
  const id = useId();
  const noteId = `${id}-note`;
  const note = error || hint;

  return (
    <div>
      <label htmlFor={id} className="block text-sm font-medium">
        {label}
      </label>
      <input
        id={id}
        aria-invalid={Boolean(error)}
        aria-describedby={note ? noteId : undefined}
        className="mt-1 w-full rounded-md border border-slate-400 bg-white px-3 py-2 aria-invalid:border-red-700"
        {...inputProps}
      />
      {note && (
        <p id={noteId} className={`mt-1 text-sm ${error ? 'text-red-700' : 'text-slate-600'}`}>
          {note}
        </p>
      )}
    </div>
  );
}
