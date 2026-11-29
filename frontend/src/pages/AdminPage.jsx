import { useCallback, useEffect, useState } from 'react'
import api, { getErrorMessage } from '../api/client.js'
import { ErrorMessage, Loading } from '../components/StatusMessage.jsx'

const initialMovie = { title: '', language: 'English', genre: '', durationMins: 120, releaseYear: new Date().getFullYear(), posterUrl: '', description: '' }
const initialTheatre = {
  name: '', city: '', screenName: 'Screen 1', rows: 8, seatsPerRow: 12,
  tiers: 'A-C Silver,D-F Gold,G-H Premium', extraScreens: [],
}
const initialShow = { movieId: '', theatreId: '', screenName: '', startTime: '', priceByTier: {} }

export default function AdminPage() {
  const [stats, setStats] = useState(null)
  const [movies, setMovies] = useState([])
  const [theatres, setTheatres] = useState([])
  const [shows, setShows] = useState([])
  const [movieForm, setMovieForm] = useState(initialMovie)
  const [theatreForm, setTheatreForm] = useState(initialTheatre)
  const [showForm, setShowForm] = useState(initialShow)
  const [editing, setEditing] = useState(null)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const refresh = useCallback(async () => {
    const [statsResponse, moviesResponse, theatresResponse, showsResponse] = await Promise.all([
      api.get('/admin/stats'),
      api.get('/admin/movies'),
      api.get('/admin/theatres'),
      api.get('/admin/shows'),
    ])
    setStats(statsResponse.data)
    setMovies(moviesResponse.data)
    setTheatres(theatresResponse.data)
    setShows(showsResponse.data)
  }, [])

  useEffect(() => {
    refresh().catch((requestError) => setError(getErrorMessage(requestError, 'Could not load admin data.')))
      .finally(() => setLoading(false))
  }, [refresh])

  function resetMovie() {
    setMovieForm(initialMovie)
    setEditing(null)
  }

  function beginEditMovie(movie) {
    setMovieForm({
      title: movie.title, language: movie.language, genre: movie.genre,
      durationMins: movie.durationMins, releaseYear: movie.releaseYear || '',
      posterUrl: movie.posterUrl || '',
      description: movie.description || '',
    })
    setEditing({ type: 'movie', id: movie.id })
  }

  async function saveMovie(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      if (editing?.type === 'movie') await api.put(`/admin/movies/${editing.id}`, movieForm)
      else await api.post('/admin/movies', movieForm)
      resetMovie()
      await refresh()
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Could not save movie.'))
    } finally {
      setBusy(false)
    }

    async function overridePoster(movie) {
      const posterUrl = window.prompt('Enter an HTTP or HTTPS poster URL', movie.posterUrl || '')
      if (posterUrl === null) return
      setError('')
      try {
        await api.put(`/admin/movies/${movie.id}/poster`, { posterUrl })
        await refresh()
      } catch (requestError) {
        setError(getErrorMessage(requestError, 'Could not update poster URL.'))
      }
    }
  }

  async function remove(path, label) {
    if (!window.confirm(`Delete this ${label}?`)) return
    setError('')
    try {
      await api.delete(path)
      await refresh()
    } catch (requestError) {
      setError(getErrorMessage(requestError, `Could not delete ${label}.`))
    }
  }

  function beginEditTheatre(theatre) {
    const screen = theatre.screens[0]
    setTheatreForm({
      name: theatre.name,
      city: theatre.city,
      screenName: screen.name,
      rows: screen.seatLayout.rows,
      seatsPerRow: screen.seatLayout.seatsPerRow,
      tiers: screen.seatLayout.tiers.map((tier) => `${tier.rowStart}-${tier.rowEnd} ${tier.tier}`).join(','),
      extraScreens: theatre.screens.slice(1),
    })
    setEditing({ type: 'theatre', id: theatre.id })
  }

  function tiersFromText(value) {
    return value.split(',').map((item) => {
      const match = item.trim().match(/^([A-Z])-([A-Z])\s+(.+)$/)
      if (!match) throw new Error('Use tier entries like A-C Silver,D-F Gold,G-H Premium.')
      return { rowStart: match[1], rowEnd: match[2], tier: match[3].trim() }
    })
  }

  async function saveTheatre(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const request = {
        name: theatreForm.name,
        city: theatreForm.city,
        screens: [{
          name: theatreForm.screenName,
          seatLayout: {
            rows: Number(theatreForm.rows),
            seatsPerRow: Number(theatreForm.seatsPerRow),
            tiers: tiersFromText(theatreForm.tiers),
          },
        }, ...theatreForm.extraScreens],
      }
      if (editing?.type === 'theatre') await api.put(`/admin/theatres/${editing.id}`, request)
      else await api.post('/admin/theatres', request)
      setTheatreForm(initialTheatre)
      setEditing(null)
      await refresh()
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Could not save theatre.'))
    } finally {
      setBusy(false)
    }
  }

  function configureShowForTheatre(theatreId, existing) {
    const theatre = theatres.find((item) => item.id === theatreId)
    const screen = theatre?.screens[0]
    setShowForm((current) => ({
      ...current,
      theatreId,
      screenName: screen?.name || '',
      priceByTier: Object.fromEntries((screen?.seatLayout.tiers || []).map((tier) => [
        tier.tier, existing?.priceByTier?.[tier.tier] || current.priceByTier[tier.tier] || '',
      ])),
    }))
  }

  function beginEditShow(show) {
    setEditing({ type: 'show', id: show.id })
    setShowForm({
      movieId: show.movieId,
      theatreId: show.theatreId,
      screenName: show.screenName,
      startTime: new Date(show.startTime).toISOString().slice(0, 16),
      priceByTier: show.priceByTier,
    })
  }

  async function saveShow(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const request = {
        ...showForm,
        startTime: new Date(showForm.startTime).toISOString(),
        priceByTier: Object.fromEntries(Object.entries(showForm.priceByTier).map(([tier, price]) => [tier, Number(price)])),
      }
      if (editing?.type === 'show') await api.put(`/admin/shows/${editing.id}`, request)
      else await api.post('/admin/shows', request)
      setShowForm(initialShow)
      setEditing(null)
      await refresh()
    } catch (requestError) {
      setError(getErrorMessage(requestError, 'Could not save show.'))
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <Loading label="Loading admin dashboard…" />
  return (
    <div className="space-y-10">
      <header>
        <p className="text-sm font-bold uppercase tracking-widest text-[#c8203f]">Showly operations</p>
        <h1 className="mt-2 text-3xl font-black">Admin dashboard</h1>
      </header>
      <ErrorMessage>{error}</ErrorMessage>
      {stats && <section className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Tickets sold" value={stats.ticketsSold} />
        <StatCard label="Confirmed revenue" value={`₹${Number(stats.revenue).toFixed(2)}`} />
        <StatCard label="Active shows" value={stats.shows.length} />
      </section>}
      {stats && <section className="rounded-2xl bg-white p-6 shadow-sm">
        <h2 className="text-lg font-black">Show occupancy</h2>
        <div className="mt-5 space-y-4">
          {stats.shows.map((show) => (
            <div className="grid gap-2 sm:grid-cols-[150px_1fr_130px] sm:items-center" key={show.showId}>
              <span className="truncate text-sm font-semibold">Show {show.showId}</span>
              <div className="h-3 overflow-hidden rounded-full bg-stone-100">
                <div className="h-full rounded-full bg-[#c8203f]" style={{ width: `${Math.min(show.occupancyPercent, 100)}%` }} />
              </div>
              <span className="text-sm text-slate-500">{show.bookedSeats}/{show.totalSeats} · {show.occupancyPercent.toFixed(1)}%</span>
            </div>
          ))}
          {stats.shows.length === 0 && <p className="text-sm text-slate-500">No shows to report.</p>}
        </div>
      </section>}

      <section className="grid gap-8 xl:grid-cols-2">
        <ManagementSection title="Movies" count={movies.length}>
          <form className="admin-form" onSubmit={saveMovie}>
            <input className="field" placeholder="Title" maxLength="200" required value={movieForm.title} onChange={(e) => setMovieForm({ ...movieForm, title: e.target.value })} />
            <div className="grid grid-cols-2 gap-3">
              <input className="field" placeholder="Language" required value={movieForm.language} onChange={(e) => setMovieForm({ ...movieForm, language: e.target.value })} />
              <input className="field" placeholder="Genre" required value={movieForm.genre} onChange={(e) => setMovieForm({ ...movieForm, genre: e.target.value })} />
            </div>
            <input className="field" type="number" min="1" placeholder="Duration in minutes" required value={movieForm.durationMins} onChange={(e) => setMovieForm({ ...movieForm, durationMins: Number(e.target.value) })} />
            <input className="field" type="number" min="1888" max="2100" placeholder="Release year" required value={movieForm.releaseYear} onChange={(e) => setMovieForm({ ...movieForm, releaseYear: Number(e.target.value) })} />
            <input className="field" placeholder="Poster URL (optional)" value={movieForm.posterUrl} onChange={(e) => setMovieForm({ ...movieForm, posterUrl: e.target.value })} />
            <textarea className="field" placeholder="Description" value={movieForm.description} onChange={(e) => setMovieForm({ ...movieForm, description: e.target.value })} />
            <FormActions busy={busy} editing={editing?.type === 'movie'} onCancel={resetMovie} />
          </form>
          <div className="mt-5"><DataTable headers={['Title', 'Language', 'Manage']} rows={movies.map((movie) => [
            movie.title, movie.language,
            <Actions key={movie.id} onEdit={() => beginEditMovie(movie)} onPoster={() => overridePoster(movie)} onDelete={() => remove(`/admin/movies/${movie.id}`, 'movie')} />,
          ])} /></div>
        </ManagementSection>

        <ManagementSection title="Theatres" count={theatres.length}>
          <form className="admin-form" onSubmit={saveTheatre}>
            <input className="field" placeholder="Theatre name" required value={theatreForm.name} onChange={(e) => setTheatreForm({ ...theatreForm, name: e.target.value })} />
            <input className="field" placeholder="City" required value={theatreForm.city} onChange={(e) => setTheatreForm({ ...theatreForm, city: e.target.value })} />
            <input className="field" placeholder="Screen name" required value={theatreForm.screenName} disabled={editing?.type === 'theatre' && shows.some((show) => show.theatreId === editing.id)} onChange={(e) => setTheatreForm({ ...theatreForm, screenName: e.target.value })} />
            <div className="grid grid-cols-2 gap-3">
              <input className="field" type="number" min="1" max="26" placeholder="Rows" required value={theatreForm.rows} disabled={editing?.type === 'theatre' && shows.some((show) => show.theatreId === editing.id)} onChange={(e) => setTheatreForm({ ...theatreForm, rows: Number(e.target.value) })} />
              <input className="field" type="number" min="1" max="50" placeholder="Seats per row" required value={theatreForm.seatsPerRow} disabled={editing?.type === 'theatre' && shows.some((show) => show.theatreId === editing.id)} onChange={(e) => setTheatreForm({ ...theatreForm, seatsPerRow: Number(e.target.value) })} />
            </div>
            <label className="form-label">Seat tiers (comma-separated ranges)
              <input className="field mt-2 w-full" required value={theatreForm.tiers} disabled={editing?.type === 'theatre' && shows.some((show) => show.theatreId === editing.id)} onChange={(e) => setTheatreForm({ ...theatreForm, tiers: e.target.value })} />
            </label>
            <FormActions busy={busy} editing={editing?.type === 'theatre'} onCancel={() => { setTheatreForm(initialTheatre); setEditing(null) }} />
          </form>
          <div className="mt-5"><DataTable headers={['Theatre', 'City', 'Screens', 'Manage']} rows={theatres.map((theatre) => [
            theatre.name, theatre.city, theatre.screens.length,
            <Actions key={theatre.id} onEdit={() => beginEditTheatre(theatre)} onDelete={() => remove(`/admin/theatres/${theatre.id}`, 'theatre')} />,
          ])} /></div>
        </ManagementSection>

        <ManagementSection title="Shows" count={shows.length}>
          <form className="admin-form" onSubmit={saveShow}>
            <select className="field" required value={showForm.movieId} onChange={(e) => setShowForm({ ...showForm, movieId: e.target.value })}>
              <option value="">Choose movie</option>
              {movies.map((movie) => <option value={movie.id} key={movie.id}>{movie.title}</option>)}
            </select>
            <select className="field" required value={showForm.theatreId} disabled={editing?.type === 'show'} onChange={(e) => configureShowForTheatre(e.target.value, editing?.type === 'show' ? shows.find((show) => show.id === editing.id) : null)}>
              <option value="">Choose theatre</option>
              {theatres.map((theatre) => <option value={theatre.id} key={theatre.id}>{theatre.name} · {theatre.city}</option>)}
            </select>
            <select className="field" required value={showForm.screenName} disabled={editing?.type === 'show'} onChange={(e) => setShowForm({ ...showForm, screenName: e.target.value })}>
              <option value="">Choose screen</option>
              {theatres.find((theatre) => theatre.id === showForm.theatreId)?.screens.map((screen) => <option key={screen.name}>{screen.name}</option>)}
            </select>
            <label className="form-label">Start time
              <input className="field mt-2 w-full" type="datetime-local" required value={showForm.startTime} onChange={(e) => setShowForm({ ...showForm, startTime: e.target.value })} />
            </label>
            {Object.entries(showForm.priceByTier).map(([tier, price]) => (
              <label className="form-label" key={tier}>{tier} price
                <input className="field mt-2 w-full" type="number" min="0.01" step="0.01" required value={price} onChange={(e) => setShowForm({ ...showForm, priceByTier: { ...showForm.priceByTier, [tier]: e.target.value } })} />
              </label>
            ))}
            <FormActions busy={busy} editing={editing?.type === 'show'} onCancel={() => { setShowForm(initialShow); setEditing(null) }} />
          </form>
          <div className="mt-5"><DataTable headers={['Show', 'Start', 'Manage']} rows={shows.map((show) => [
            show.id, new Date(show.startTime).toLocaleString(),
            <Actions key={show.id} onEdit={() => beginEditShow(show)} onDelete={() => remove(`/admin/shows/${show.id}`, 'show')} />,
          ])} /></div>
        </ManagementSection>
      </section>
    </div>
  )
}

function StatCard({ label, value }) {
  return <article className="rounded-2xl bg-white p-6 shadow-sm">
    <p className="text-sm font-semibold text-slate-500">{label}</p>
    <p className="mt-2 text-3xl font-black">{value}</p>
  </article>
}

function ManagementSection({ title, count, children }) {
  return <section className="min-w-0 rounded-2xl bg-white p-5 shadow-sm sm:p-6">
    <h2 className="text-xl font-black">{title} <span className="text-sm font-semibold text-slate-400">({count})</span></h2>
    {children}
  </section>
}

function DataTable({ headers, rows }) {
  return <div className="overflow-x-auto">
    <table className="w-full text-left text-sm">
      <thead><tr>{headers.map((header) => <th className="border-b border-stone-100 px-2 py-3 font-bold text-slate-500" key={header}>{header}</th>)}</tr></thead>
      <tbody>{rows.map((row, index) => <tr className="border-b border-stone-50 last:border-0" key={index}>
        {row.map((cell, cellIndex) => <td className="px-2 py-3" key={cellIndex}>{cell}</td>)}
      </tr>)}</tbody>
    </table>
  </div>
}

function Actions({ onEdit, onDelete, onPoster }) {
  return <div className="flex gap-3 text-xs font-bold">
    <button className="text-[#c8203f]" onClick={onEdit}>Edit</button>
    {onPoster && <button className="text-slate-500" onClick={onPoster}>Poster</button>}
    <button className="text-slate-500" onClick={onDelete}>Delete</button>
  </div>
}

function FormActions({ busy, editing, onCancel }) {
  return <div className="flex gap-3">
    <button className="primary-button flex-1" disabled={busy}>{busy ? 'Saving…' : editing ? 'Save changes' : 'Create'}</button>
    {editing && <button className="secondary-button" type="button" onClick={onCancel}>Cancel</button>}
  </div>
}
