import { describe, expect, it } from 'vitest';
import { toApiRequestError } from '../api/client.js';

describe('toApiRequestError', () => {
  it('keeps the message, code and field errors from the backend', () => {
    const fieldErrors = [{ field: 'question', message: 'Question must not be empty.' }];
    const error = toApiRequestError({
      response: {
        status: 400,
        data: { code: 'VALIDATION_FAILED', message: 'Question must not be empty.', fieldErrors },
      },
    });

    expect(error).toMatchObject({
      status: 400,
      code: 'VALIDATION_FAILED',
      message: 'Question must not be empty.',
      fieldErrors,
    });
  });

  it('explains when the server cannot be reached', () => {
    const error = toApiRequestError(new Error('ECONNREFUSED'));

    expect(error.code).toBe('NETWORK_ERROR');
    expect(error.message).toMatch(/cannot reach the server/i);
  });

  it('does not show a response that is not in the shared format', () => {
    const error = toApiRequestError({ response: { status: 502, data: '<html>Bad gateway</html>' } });

    expect(error).toMatchObject({ status: 502, code: 'UNKNOWN', fieldErrors: [] });
    expect(error.message).not.toContain('html');
  });
});
