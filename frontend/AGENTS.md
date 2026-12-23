# Frontend (React)

React 18, Vite, React Router, Axios, Tailwind CSS. JavaScript with JSX.

## Structure (`src`)

- `api` HTTP calls; the only place that uses Axios
- `components` reusable UI
- `pages` one component per route
- `hooks` shared stateful logic
- `tests` Vitest and Testing Library

## Conventions

- Function components, PascalCase filenames; hooks start with `use`.
- Call only Spring Boot, through relative URLs. Vite proxies them in development.
- API functions reject with `ApiRequestError`; components show its message.
- Every data view handles loading, error and empty states.
- Query the UI by role or label in tests.

## Commands

- `npm run dev`, `npm test`, `npm run lint`, `npm run build`
