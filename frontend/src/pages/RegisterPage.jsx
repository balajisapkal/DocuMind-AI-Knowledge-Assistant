import { Link, useLocation } from 'react-router-dom';
import AuthForm from '../components/AuthForm.jsx';
import useAuth from '../hooks/useAuth.js';

const FIELDS = [
  { name: 'name', label: 'Name', type: 'text', autoComplete: 'name', maxLength: 100 },
  { name: 'email', label: 'Email', type: 'email', autoComplete: 'username', maxLength: 255 },
  {
    name: 'password',
    label: 'Password',
    hint: 'At least 8 characters.',
    type: 'password',
    autoComplete: 'new-password',
    minLength: 8,
  },
];

export default function RegisterPage() {
  const { register } = useAuth();
  const { state } = useLocation();

  return (
    <AuthForm
      title="Create an account"
      fields={FIELDS}
      submitLabel="Create account"
      busyLabel="Creating account…"
      onSubmit={register}
      footer={
        <>
          Already have an account?{' '}
          <Link to="/login" state={state} className="text-teal-800 underline">
            Log in
          </Link>
        </>
      }
    />
  );
}
