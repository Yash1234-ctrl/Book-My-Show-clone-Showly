import { useCallback, useEffect, useMemo, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import api, { getErrorMessage } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { ErrorMessage, Loading } from '../components/StatusMessage.jsx'
import MoviePoster from '../components/MoviePoster.jsx'

function effectiveStatus(seat, ownSeats, now) {
  if (ownSeats.includes(seat.seatLabel)) return 'OWN_HELD'
  if (seat.status === 'HELD' && seat.heldUntil && new Date(seat.heldUntil).getTime() <= now) return 'AVAILABLE'
  return seat.status
}

export default function SeatSelectionPage() {
  const { showId } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated } = useAuth()
  const [show, setShow] = useState(null)
  const [seats, setSeats] = useState([])
  const [selected, setSelected] = useState([])
  const [heldSeats, setHeldSeats] = useState([])
  const [heldUntil, setHeldUntil] = useState(null)
  const [now, setNow] = useState(Date.now())
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [paymentModal, setPaymentModal] = useState(false)
  const [confirmation, setConfirmation] = useState(null)

  const refreshSeats = useCallback(async (signal) => {
    const { data } = await api.get(`/shows/${showId}/seats`, { signal })
    setSeats(data)
  }, [showId])

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      refreshSeats(controller.signal),
      api.get(`/shows/${showId}`, { signal: controller.signal }).then(({ data }) => setShow(data)),
    ])
      .catch((requestError) => {
        if (!controller.signal.aborted) setError(getErrorMessage(requestError, 'Could not load seats.'))
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    const poll = window.setInterval(() => {
      refreshSeats().catch((requestError) => setError(getErrorMessage(requestError, 'Could not refresh seat availability.')))
    }, 5000)
    const clock = window.setInterval(() => setNow(Date.now()), 1000)
    return () => {
      controller.abort()
      window.clearInterval(poll)
      window.clearInterval(clock)
    }
  }, [refreshSeats])

  useEffect(() => {
    const saved = sessionStorage.getItem(`showly.selected.${showId}`)
    if (saved) {
      try {
        setSelected(JSON.parse(saved))
      } catch {
        sessionStorage.removeItem(`showly.selected.${showId}`)
      }
    }
  }, [showId])

  useEffect(() => {
    sessionStorage.setItem(`showly.selected.${showId}`, JSON.stringify(selected))
  }, [selected, showId])

  const ownSeats = useMemo(() => heldSeats.filter(() => heldUntil && new Date(heldUntil).getTime() > now), [heldSeats, heldUntil, now])
  const seatByLabel = useMemo(() => new Map(seats.map((seat) => [seat.seatLabel, seat])), [seats])
  const selectedTotal = selected.reduce((total, label) => total + Number(seatByLabel.get(label)?.price || 0), 0)
  const heldTotal = ownSeats.reduce((total, label) => total + Number(seatByLabel.get(label)?.price || 0), 0)
  const checkoutSubtotal = heldTotal
  const convenienceFee = ownSeats.length * 30
  const taxAmount = convenienceFee * 0.18
  const checkoutTotal = checkoutSubtotal + convenienceFee + taxAmount
  const secondsLeft = heldUntil ? Math.max(0, Math.ceil((new Date(heldUntil).getTime() - now) / 1000)) : 0

  function toggleSeat(seat) {
    if (effectiveStatus(seat, ownSeats, now) !== 'AVAILABLE' || busy) return
    setSelected((current) => current.includes(seat.seatLabel)
      ? current.filter((label) => label !== seat.seatLabel)
      : current.length < 12 ? [...current, seat.seatLabel] : current)
  }

  async function holdSelected() {
    if (!isAuthenticated) {
      sessionStorage.setItem(`showly.selected.${showId}`, JSON.stringify(selected))
      navigate('/login', { state: { from: location } })
      return
    }
    setBusy(true)
    setError('')
    try {
      const { data } = await api.post(`/shows/${showId}/hold`, { seatLabels: selected })
      setHeldSeats(data.seatLabels)
      setHeldUntil(data.heldUntil)
      setSelected([])
      await refreshSeats()
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'One or more selected seats are no longer available.'))
      await refreshSeats().catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  async function releaseHeld() {
    setBusy(true)
    setError('')
    try {
      await api.post(`/shows/${showId}/release`, { seatLabels: ownSeats })
      setHeldSeats([])
      setHeldUntil(null)
      await refreshSeats()
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Could not release your seats.'))
    } finally {
      setBusy(false)
    }
  }

  async function pay() {
    if (!isAuthenticated) {
      sessionStorage.setItem(`showly.selected.${showId}`, JSON.stringify(ownSeats))
      navigate('/login', { state: { from: location } })
      return
    }
    setPaymentModal(true)
  }

  async function confirmPayment() {
    setBusy(true)
    setError('')
    try {
      const { data } = await api.post('/payments/mock', {
        paymentId: crypto.randomUUID(),
        showId,
        seatLabels: ownSeats,
      })
      setConfirmation(data)
      sessionStorage.removeItem(`showly.selected.${showId}`)
      setPaymentModal(false)
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Payment could not be confirmed. Your hold may have expired.'))
      await refreshSeats().catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <Loading label="Loading the seat map…" />

  const rows = [...new Set(seats.map((seat) => seat.seatLabel.match(/^[A-Z]+/)?.[0]).filter(Boolean))]
  return (
    <>
    {show && (
      <section className="mb-7 flex items-center gap-5 rounded-3xl bg-white p-5 shadow-sm">
        <div className="h-32 w-24 shrink-0 overflow-hidden rounded-xl bg-gradient-to-br from-slate-900 to-[#c8203f]">
          <MoviePoster movie={{ title: show.movieTitle, posterUrl: show.posterUrl }} />
        </div>
        <div>
          {show.movieStatus === 'COMING_SOON' && <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">Advance booking</span>}
          <h1 className="mt-2 text-2xl font-black">{show.movieTitle}</h1>
          <p className="mt-1 text-sm text-slate-500">{show.theatreName} · {show.city} · {show.screenName}</p>
          <p className="mt-1 text-sm font-bold text-[#c8203f]">{new Date(show.startTime).toLocaleString()}</p>
        </div>
      </section>
    )}
    <div className="grid gap-8 lg:grid-cols-[1fr_320px]">
      <section className="min-w-0 space-y-7">
        <div>
          <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">Make it your night</p>
          <h1 className="mt-2 text-3xl font-black">Choose your seats</h1>
          <p className="mt-2 text-sm text-slate-500">Availability refreshes every five seconds.</p>
        </div>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="rounded-2xl bg-white p-4 shadow-sm sm:p-8">
          <div className="mx-auto mb-10 max-w-2xl">
            <div className="h-1 rounded-full bg-gradient-to-r from-transparent via-[#c8203f] to-transparent" />
            <p className="mt-3 text-center text-xs font-bold uppercase tracking-[0.35em] text-slate-400">Screen</p>
          </div>
          <div className="space-y-3 overflow-x-auto">
            {rows.map((row) => {
              const rowSeats = seats.filter((seat) => seat.seatLabel.startsWith(row))
              return (
                <div className="flex min-w-max items-center justify-center gap-2" key={row}>
                  <span className="w-6 text-sm font-bold text-slate-400">{row}</span>
                  {rowSeats.map((seat) => {
                    const status = effectiveStatus(seat, ownSeats, now)
                    const isSelected = selected.includes(seat.seatLabel)
                    const color = isSelected ? 'bg-[#c8203f] text-white'
                      : status === 'OWN_HELD' ? 'bg-amber-400 text-slate-950'
                        : status === 'BOOKED' ? 'cursor-not-allowed bg-slate-300 text-slate-500'
                          : status === 'HELD' ? 'cursor-not-allowed bg-rose-100 text-rose-400'
                            : 'bg-emerald-100 text-emerald-900 hover:bg-emerald-200'
                    return (
                      <button aria-label={`${seat.seatLabel}, ${seat.tier}, ${isSelected ? 'selected' : status.toLowerCase()}`}
                        className={`h-9 w-9 rounded-t-xl text-[10px] font-bold transition ${color}`}
                        disabled={status !== 'AVAILABLE' && !isSelected}
                        key={seat.seatLabel} onClick={() => toggleSeat(seat)} title={`${seat.seatLabel} · ${seat.tier} · ₹${seat.price}`}>
                        {seat.seatLabel.match(/[0-9]+$/)?.[0]}
                      </button>
                    )
                  })}
                  <span className="w-6 text-sm font-bold text-slate-400">{row}</span>
                </div>
              )
            })}
          </div>
          <div className="mt-8 flex flex-wrap justify-center gap-4 text-xs text-slate-600">
            <Legend color="bg-emerald-100" label="Available" />
            <Legend color="bg-[#c8203f]" label="Selected" />
            <Legend color="bg-amber-400" label="Your hold" />
            <Legend color="bg-rose-100" label="Held" />
            <Legend color="bg-slate-300" label="Booked" />
          </div>
          <div className="mt-5 flex flex-wrap justify-center gap-3 text-xs">
            {[...new Set(seats.map((seat) => seat.tier))].map((tier) => (
              <span className="rounded-full bg-stone-100 px-3 py-1.5" key={tier}>{tier}: ₹{seats.find((seat) => seat.tier === tier)?.price}</span>
            ))}
          </div>
        </div>
      </section>
      <aside className="h-fit space-y-5 rounded-2xl bg-white p-6 shadow-sm">
        <div>
          <p className="text-sm font-semibold text-slate-500">Your selection</p>
          <p className="mt-2 text-lg font-black">{[...ownSeats, ...selected].join(', ') || 'No seats selected'}</p>
        </div>
        {selected.length > 0 && <p className="text-sm text-slate-600">Selection subtotal: ₹{selectedTotal.toFixed(2)}</p>}
        {ownSeats.length > 0 && (
          <>
            <div className="rounded-xl bg-amber-50 p-4 text-amber-900">
              <p className="text-xs font-bold uppercase tracking-wider">Hold expires in</p>
              <p className="mt-1 text-2xl font-black">{String(Math.floor(secondsLeft / 60)).padStart(2, '0')}:{String(secondsLeft % 60).padStart(2, '0')}</p>
            </div>
            <div className="flex justify-between border-t border-stone-100 pt-4 font-bold">
              <span>Tickets</span><span>₹{checkoutSubtotal.toFixed(2)}</span>
            </div>
            <div className="flex justify-between text-sm text-slate-500"><span>Convenience fee</span><span>₹{convenienceFee.toFixed(2)}</span></div>
            <div className="flex justify-between text-sm text-slate-500"><span>Tax</span><span>₹{taxAmount.toFixed(2)}</span></div>
            <div className="flex justify-between border-t border-stone-100 pt-3 text-lg font-black"><span>Total</span><span>₹{checkoutTotal.toFixed(2)}</span></div>
            <button className="primary-button w-full" disabled={busy || secondsLeft === 0} onClick={pay}>
              {busy ? 'Processing…' : 'Pay & confirm'}
            </button>
            <button className="secondary-button w-full" disabled={busy} onClick={releaseHeld}>Release seats</button>
          </>
        )}
        {selected.length > 0 && <button className="primary-button w-full" disabled={busy} onClick={holdSelected}>
          {busy ? 'Holding…' : `Hold ${selected.length} seat${selected.length === 1 ? '' : 's'} for 8 minutes`}
        </button>}
        <p className="text-xs leading-5 text-slate-400">Choose up to 12 seats. Your selection is secured only after the hold succeeds.</p>
      </aside>
    </div>
    {paymentModal && (
      <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/60 p-4">
        <div className="w-full max-w-md rounded-3xl bg-white p-7 shadow-2xl">
          <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">Test mode</p>
          <h2 className="mt-2 text-2xl font-black">Confirm payment</h2>
          <div className="mt-5 space-y-2 rounded-2xl bg-stone-50 p-5">
            <div className="flex justify-between"><span>Seats</span><b>{ownSeats.join(', ')}</b></div>
            <div className="flex justify-between"><span>Tickets</span><b>₹{checkoutSubtotal.toFixed(2)}</b></div>
            <div className="flex justify-between text-sm text-slate-500"><span>Convenience fee</span><span>₹{convenienceFee.toFixed(2)}</span></div>
            <div className="flex justify-between text-sm text-slate-500"><span>Tax</span><span>₹{taxAmount.toFixed(2)}</span></div>
            <div className="flex justify-between border-t border-stone-200 pt-3 text-lg"><span>Total</span><b>₹{checkoutTotal.toFixed(2)}</b></div>
          </div>
          <div className="mt-6 flex gap-3">
            <button className="secondary-button flex-1" disabled={busy} onClick={() => setPaymentModal(false)}>Cancel</button>
            <button className="primary-button flex-1" disabled={busy} onClick={confirmPayment}>{busy ? 'Processing…' : 'Pay now'}</button>
          </div>
        </div>
      </div>
    )}
    {confirmation && (
      <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/60 p-4">
        <div className="w-full max-w-md rounded-3xl bg-white p-7 text-center shadow-2xl">
          <p className="text-sm font-bold uppercase tracking-widest text-emerald-700">Booking confirmed</p>
          <h2 className="mt-2 text-2xl font-black">{show?.movieTitle}</h2>
          <div className="mx-auto my-5 grid h-32 w-32 grid-cols-8 gap-0.5 rounded-xl bg-white p-2" aria-label="Booking QR">
            {Array.from({ length: 64 }, (_, index) => (
              <i key={index} className={`${((index * 7 + confirmation.id.length * 3) % 5) < 2 ? 'bg-slate-950' : 'bg-white'} rounded-[1px]`} />
            ))}
          </div>
          <p className="text-sm text-slate-500">Seats: <b className="text-slate-950">{confirmation.seats.join(', ')}</b></p>
          <p className="mt-2 text-xl font-black">₹{Number(confirmation.totalAmount).toFixed(2)}</p>
          <button className="primary-button mt-6 w-full" onClick={() => navigate('/bookings')}>View My Bookings</button>
        </div>
      </div>
    )}
    </>
  )
}

function Legend({ color, label }) {
  return <span className="inline-flex items-center gap-2"><i className={`h-3 w-3 rounded-sm ${color}`} />{label}</span>
}
