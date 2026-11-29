import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { ErrorMessage } from '../components/StatusMessage.jsx'
import { useAuth } from '../auth/AuthContext.jsx'
import { getErrorMessage } from '../api/client.js'

export default function AccountPage({ mode }) {
  const isRegister = mode === 'register'
  const { login, register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const returnTo = location.state?.from?.pathname || '/bookings'
  const returnSearch = location.state?.from?.search || ''

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const credentials = isRegister ? { name, email, password } : { email, password }
      if (isRegister) await register(credentials)
      else await login(credentials)
      navigate(`${returnTo}${returnSearch}`, {
        replace: true,
        state: location.state?.from?.state,
      })
    } catch (requestError) {
      setError(getErrorMessage(requestError, isRegister ? 'Could not create your account.' : 'Could not sign in.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="mx-auto max-w-md rounded-3xl bg-white p-7 shadow-sm sm:p-10">
      <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">Welcome to Showly</p>
      <h1 className="mt-2 text-3xl font-black">{isRegister ? 'Create your account' : 'Good to see you again'}</h1>
      <form className="mt-7 space-y-5" onSubmit={submit}>
        {isRegister && <label className="form-label">Name
          <input className="field mt-2 w-full" autoComplete="name" maxLength="100" required value={name} onChange={(event) => setName(event.target.value)} />
        </label>}
        <label className="form-label">Email
          <input className="field mt-2 w-full" type="email" autoComplete="email" maxLength="254" required value={email} onChange={(event) => setEmail(event.target.value)} />
        </label>
        <label className="form-label">Password
          <input className="field mt-2 w-full" type="password" autoComplete={isRegister ? 'new-password' : 'current-password'} minLength="8" maxLength="128" required value={password} onChange={(event) => setPassword(event.target.value)} />
        </label>
        <ErrorMessage>{error}</ErrorMessage>
        <button className="primary-button w-full" disabled={busy}>{busy ? 'Please wait…' : isRegister ? 'Create account' : 'Log in'}</button>
      </form>
      <p className="mt-6 text-center text-sm text-slate-500">
        {isRegister ? 'Already a member?' : 'New to Showly?'}{' '}
        <Link className="font-bold text-[#c8203f] hover:underline" to={isRegister ? '/login' : '/register'}>
          {isRegister ? 'Log in' : 'Create an account'}
        </Link>
      </p>
    </div>
  )
}
