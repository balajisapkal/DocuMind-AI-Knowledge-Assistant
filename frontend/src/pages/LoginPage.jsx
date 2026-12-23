import { Link, useLocation } from 'react-router-dom';
import AuthForm from '../components/AuthForm.jsx';
import useAuth from '../hooks/useAuth.js';

const FIELDS = [
  { name: 'email', label: 'Email', type: 'email', autoComplete: 'username' },
  { name: 'password', label: 'Password', type: 'password', autoComplete: 'current-password' },
];

export default function LoginPage() {
  const { login, expired } = useAuth();
  const { state } = useLocation();

  return (
    <AuthForm
      title="Log in"
      notice={expired ? 'Your session has expired. Please log in again.' : null}
      fields={FIELDS}
      submitLabel="Log in"
      busyLabel="Logging in…"
      onSubmit={login}
      footer={
        <>
          New to DocuMind?{' '}
          <Link to="/register" state={state} className="text-teal-800 underline">
            Create an account
          </Link>
        </>
      }
    />
  );
}
