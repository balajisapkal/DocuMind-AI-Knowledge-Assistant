import { useState } from 'react';
import FormField from './FormField.jsx';

/** fields: [{ name, label, hint?, ...input attributes }]. onSubmit receives { [name]: value }. */
export default function AuthForm({ title, notice, fields, submitLabel, busyLabel, onSubmit, footer }) {
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    if (busy) return;
    const values = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    setError(null);
    try {
      await onSubmit(values);
    } catch (failure) {
      setError(failure);
    } finally {
      setBusy(false);
    }
  }

  const fieldError = (name) => error?.fieldErrors?.find(({ field }) => field === name)?.message;
  const shownOnFields = fields.some(({ name }) => fieldError(name));

  return (
    <section className="mx-auto max-w-sm">
      <h1 className="text-2xl font-semibold">{title}</h1>
      {notice && !error && (
        <p role="status" className="mt-4 rounded-md bg-amber-50 px-4 py-3 text-amber-900">
          {notice}
        </p>
      )}
      {error && !shownOnFields && (
        <p role="alert" className="mt-4 rounded-md bg-red-50 px-4 py-3 text-red-800">
          {error.message}
        </p>
      )}
      <form onSubmit={handleSubmit} className="mt-6 space-y-4">
        {fields.map(({ name, ...field }) => (
          <FormField key={name} name={name} error={fieldError(name)} required {...field} />
        ))}
        <button
          type="submit"
          disabled={busy}
          className="w-full rounded-md bg-teal-800 px-4 py-2 text-white hover:bg-teal-900 disabled:opacity-60"
        >
          {busy ? busyLabel : submitLabel}
        </button>
      </form>
      <p className="mt-4 text-slate-600">{footer}</p>
    </section>
  );
}
