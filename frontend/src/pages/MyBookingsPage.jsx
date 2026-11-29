import { useEffect, useState } from 'react'
import api, { getErrorMessage } from '../api/client.js'
import { EmptyState, ErrorMessage, Loading } from '../components/StatusMessage.jsx'
import MoviePoster from '../components/MoviePoster.jsx'

export default function MyBookingsPage() {
  const [bookings, setBookings] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [showDetails, setShowDetails] = useState({})

  useEffect(() => {
    const controller = new AbortController()
    api.get('/bookings/me', { signal: controller.signal })
      .then(async ({ data }) => {
        setBookings(data)
        const details = {}
        let detailsError = ''
        await Promise.all([...new Set(data.map((booking) => booking.showId))].map(async (showId) => {
          try {
            const response = await api.get(`/shows/${showId}`)
            details[showId] = response.data
          } catch (requestError) {
            detailsError ||= getErrorMessage(requestError, 'Could not load movie details for a booking.')
          }
        }))
        setShowDetails(details)
        if (detailsError) setError(detailsError)
      })
      .catch((requestError) => {
        if (!controller.signal.aborted) setError(getErrorMessage(requestError, 'Could not load your bookings.'))
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [])

  async function cancel(bookingId) {
    setError('')
    try {
      const { data } = await api.post(`/bookings/${bookingId}/cancel`)
      setBookings((current) => current.map((booking) => booking.id === bookingId ? data : booking))
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Could not cancel this booking.'))
    }
  }

  if (loading) return <Loading label="Loading your bookings…" />
  return (
    <section className="space-y-6">
      <div>
        <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">Your plans</p>
        <h1 className="mt-2 text-3xl font-black">My bookings</h1>
      </div>
      <ErrorMessage>{error}</ErrorMessage>
      {bookings.length === 0 ? <EmptyState>No bookings yet. Find a movie and pick your seats.</EmptyState> : (
        <div className="grid gap-4">
          {bookings.map((booking) => (
            <article className="flex flex-col gap-5 rounded-2xl bg-white p-6 shadow-sm sm:flex-row sm:items-center" key={booking.id}>
              {showDetails[booking.showId] && (
                <div className="h-32 w-24 shrink-0 overflow-hidden rounded-xl bg-gradient-to-br from-slate-900 to-[#c8203f]">
                  <MoviePoster movie={{ title: showDetails[booking.showId].movieTitle, posterUrl: showDetails[booking.showId].posterUrl }} />
                </div>
              )}
              <div className="flex-1">
                <p className="text-xs font-bold uppercase tracking-widest text-slate-400">Booking {booking.id}</p>
                <h2 className="mt-2 text-xl font-black">{showDetails[booking.showId]?.movieTitle || `Show ${booking.showId}`}</h2>
                <p className="mt-1 text-sm text-slate-600">Seats: {booking.seats.join(', ')}</p>
                <p className="mt-1 text-sm text-slate-500">{new Date(booking.createdAt).toLocaleString()}</p>
              </div>
              <div className="flex items-center justify-between gap-5 sm:justify-end">
                <div className="text-right">
                  <p className="font-black">₹{Number(booking.totalAmount).toFixed(2)}</p>
                  <p className={`mt-1 text-xs font-bold ${booking.status === 'CONFIRMED' ? 'text-emerald-700' : 'text-slate-500'}`}>{booking.status}</p>
                </div>
                {booking.status === 'CONFIRMED' && <button className="secondary-button" onClick={() => cancel(booking.id)}>Cancel</button>}
              </div>
            </article>
          ))}
        </div>
      )}
    </section>
  )
}
