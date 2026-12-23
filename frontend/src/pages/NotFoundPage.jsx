import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <section>
      <h1 className="text-2xl font-semibold">Page not found</h1>
      <p className="mt-2 text-slate-600">Check the address, or go back to the start.</p>
      <Link to="/" className="mt-4 inline-block text-teal-800 underline">
        Go to the start page
      </Link>
    </section>
  );
}
