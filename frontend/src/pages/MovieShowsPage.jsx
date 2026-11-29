import { useEffect, useMemo, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import api, { getErrorMessage } from '../api/client.js'
import { EmptyState, ErrorMessage, Loading } from '../components/StatusMessage.jsx'
import MoviePoster from '../components/MoviePoster.jsx'

export default function MovieShowsPage() {
  const { movieId } = useParams()
  const [movie, setMovie] = useState(null)
  const [shows, setShows] = useState([])
  const [selectedDate, setSelectedDate] = useState('')
  const [selectedTheatre, setSelectedTheatre] = useState('All theatres')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      api.get(`/movies/${movieId}`, { signal: controller.signal }),
      api.get(`/movies/${movieId}/shows`, { signal: controller.signal }),
    ]).then(([movieResponse, showResponse]) => {
      setMovie(movieResponse.data)
      setShows(showResponse.data)
      const dates = [...new Set(showResponse.data.map((show) =>
        new Date(show.startTime).toLocaleDateString('en-CA')))].sort()
      setSelectedDate(dates[0] || '')
    }).catch((requestError) => {
      if (!controller.signal.aborted) setError(getErrorMessage(requestError, 'Could not load this movie.'))
    }).finally(() => {
      if (!controller.signal.aborted) setLoading(false)
    })
    return () => controller.abort()
  }, [movieId])

  const dates = useMemo(() => [...new Set(shows.map((show) =>
    new Date(show.startTime).toLocaleDateString('en-CA')))].sort(), [shows])
  const theatres = useMemo(() => ['All theatres', ...new Set(shows.map((show) => show.theatreName))], [shows])
  const filteredShows = useMemo(() => shows.filter((show) =>
    new Date(show.startTime).toLocaleDateString('en-CA') === selectedDate
    && (selectedTheatre === 'All theatres' || show.theatreName === selectedTheatre)), [shows, selectedDate, selectedTheatre])

  if (loading) return <Loading label="Loading movie and showtimes…" />
  if (error) return <ErrorMessage>{error}</ErrorMessage>

  return (
    <div className="space-y-8">
      <Link className="text-sm font-bold text-[#c8203f] hover:underline" to="/">← All movies</Link>
      <section className="grid gap-8 rounded-3xl bg-white p-6 shadow-sm sm:grid-cols-[220px_1fr] sm:p-9">
        <div className="flex min-h-56 items-center justify-center overflow-hidden rounded-2xl bg-gradient-to-br from-slate-900 to-[#c8203f] p-5 text-center text-2xl font-black text-white">
          <MoviePoster movie={movie} fallbackClassName="text-2xl font-black text-white" />
        </div>
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-3">
            <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">{movie.language} · {movie.genre}</p>
            {movie.status === 'COMING_SOON' && <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">Advance booking</span>}
          </div>
          <h1 className="text-4xl font-black">{movie.title}</h1>
          <p className="text-slate-600">{movie.durationMins} minutes</p>
          {movie.releaseDate && (
            <p className="text-slate-600">
              Release date: {new Date(`${movie.releaseDate}T12:00:00`).toLocaleDateString('en-IN')}
            </p>
          )}
          <p className="leading-7 text-slate-600">{movie.description}</p>
        </div>
      </section>
      <section className="space-y-5">
        <h2 className="text-2xl font-black">Choose date, theatre and showtime</h2>
        {shows.length === 0 ? <EmptyState>No upcoming shows are available for this movie.</EmptyState> : (
          <>
            <div className="flex gap-2 overflow-x-auto pb-2">
              {dates.map((date) => (
                <button key={date} onClick={() => setSelectedDate(date)}
                  className={`min-w-24 rounded-2xl px-4 py-3 text-sm ${selectedDate === date ? 'bg-[#c8203f] text-white' : 'bg-white text-slate-700 shadow-sm'}`}>
                  <b>{new Date(`${date}T12:00:00`).toLocaleDateString('en-IN', { weekday: 'short' })}</b>
                  <span className="block text-xs">{new Date(`${date}T12:00:00`).toLocaleDateString('en-IN', { day: '2-digit', month: 'short' })}</span>
                </button>
              ))}
            </div>
            <label className="form-label block max-w-xs">Theatre
              <select className="field mt-2 w-full" value={selectedTheatre} onChange={(event) => setSelectedTheatre(event.target.value)}>
                {theatres.map((theatre) => <option key={theatre}>{theatre}</option>)}
              </select>
            </label>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {filteredShows.map((show) => (
                <article className="rounded-2xl border border-stone-200 bg-white p-5" key={show.id}>
                  <p className="font-bold">{show.theatreName}</p>
                  <p className="text-sm text-slate-500">{show.city} · {show.screenName}</p>
                  <p className="mt-4 text-lg font-black text-[#c8203f]">{new Date(show.startTime).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })}</p>
                  <p className="mt-2 text-xs text-slate-500">From ₹{Math.min(...Object.values(show.priceByTier).map(Number))} per seat</p>
                  <Link className="mt-5 inline-flex rounded-full bg-slate-950 px-5 py-2.5 text-sm font-bold text-white hover:bg-[#c8203f]" to={`/shows/${show.id}/seats`}>
                    Select seats
                  </Link>
                </article>
              ))}
            </div>
          </>
        )}
      </section>
    </div>
  )
}
