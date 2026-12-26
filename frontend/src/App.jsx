import { useCallback, useEffect, useRef, useState } from 'react';
import { api } from './api.js';

export default function App() {
  const [token, setToken] = useState(sessionStorage.getItem('token'));
  const signIn = (t) => { sessionStorage.setItem('token', t); setToken(t); };
  const signOut = () => { sessionStorage.removeItem('token'); setToken(null); };
  return (
    <main>
      <h1>Digital Wallet</h1>
      {token ? <Dashboard token={token} onSignOut={signOut} /> : <Login onSignIn={signIn} />}
    </main>
  );
}

function Login({ onSignIn }) {
  const [error, setError] = useState('');
  async function submit(e) {
    e.preventDefault();
    const action = e.nativeEvent.submitter.value;
    const body = Object.fromEntries(new FormData(e.target));
    try {
      onSignIn((await api(`/auth/${action}`, { body })).token);
    } catch (err) {
      setError(err.message);
    }
  }
  return (
    <form onSubmit={submit}>
      <input name="email" type="email" placeholder="Email" required />
      <input name="password" type="password" placeholder="Password (8+ characters)" minLength={8} required />
      <button value="login">Log in</button>
      <button value="register">Register</button>
      {error && <p role="alert">{error}</p>}
    </form>
  );
}

function Dashboard({ token, onSignOut }) {
  const [balance, setBalance] = useState(null);
  const [history, setHistory] = useState({ items: [], page: 0, totalPages: 0 });
  const [page, setPage] = useState(0);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      const [w, h] = await Promise.all([
        api('/wallet', { token }),
        api(`/transactions?page=${page}`, { token }),
      ]);
      setBalance(w.balance);
      setHistory(h);
      setError('');
    } catch (err) {
      if (err.status === 401) onSignOut();
      else setError(err.message);
    }
  }, [token, page]);

  useEffect(() => { load(); }, [load]);

  return (
    <>
      <button onClick={onSignOut}>Log out</button>
      <h2>Balance: ₹{balance ?? '...'}</h2>
      {error && <p role="alert">{error}</p>}
      <MoneyForm title="Add money (mock)" path="/wallet/top-up" token={token} onDone={load} />
      <MoneyForm title="Send money" path="/transfers" token={token} onDone={load} withRecipient />
      <h3>History</h3>
      <table>
        <tbody>
          {history.items.map((t) => (
            <tr key={t.id}>
              <td>{new Date(t.createdAt).toLocaleString()}</td>
              <td>{t.type}</td>
              <td>₹{t.amount}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <button disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
      <button disabled={page + 1 >= history.totalPages} onClick={() => setPage(page + 1)}>Next</button>
    </>
  );
}

function MoneyForm({ title, path, token, onDone, withRecipient }) {
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  // The same key is reused when a failed request is retried, so money moves only once.
  const key = useRef(crypto.randomUUID());

  async function submit(e) {
    e.preventDefault();
    const form = e.target;
    const body = Object.fromEntries(new FormData(form));
    setBusy(true);
    try {
      await api(path, { token, body, idempotencyKey: key.current });
      key.current = crypto.randomUUID();
      form.reset();
      setMessage('Done');
      await onDone();
    } catch (err) {
      setMessage(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} onChange={() => { key.current = crypto.randomUUID(); }}>
      <h3>{title}</h3>
      {withRecipient && <input name="toEmail" type="email" placeholder="Recipient email" required />}
      <input name="amount" type="number" min="1" max="100000" step="0.01" placeholder="Amount" required />
      <button disabled={busy}>{busy ? 'Please wait' : 'Submit'}</button>
      <p role="status">{message}</p>
    </form>
  );
}
