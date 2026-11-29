import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import api, { getErrorMessage } from '../api/client.js'
import { ErrorMessage } from '../components/StatusMessage.jsx'
import MoviePoster from '../components/MoviePoster.jsx'

const languages = ['All languages', 'English', 'Hindi', 'Tamil', 'Telugu', 'Marathi', 'Kannada']
const movieGridClass = 'grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4'

export default function HomePage() {
  const [title, setTitle] = useState('')
  const [language, setLanguage] = useState('')
  const [movies, setMovies] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [activeSlide, setActiveSlide] = useState(0)
  const [previousSlide, setPreviousSlide] = useState(null)
  const [isHeroPaused, setIsHeroPaused] = useState(false)
  const [visibleMovieIds, setVisibleMovieIds] = useState(() => new Set())
  const movieGridRef = useRef(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api.get('/movies', {
      params: { title: title || undefined, language: language || undefined, page: 0, size: 50 },
      signal: controller.signal,
    }).then(({ data }) => {
      if (!Array.isArray(data.content)) throw new Error('Movie API returned an unexpected response.')
      setActiveSlide(0)
      setPreviousSlide(null)
      setVisibleMovieIds(new Set())
      setMovies(data.content)
    })
      .catch((requestError) => {
        if (!controller.signal.aborted) setError(getErrorMessage(requestError, 'Could not load movies.'))
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [title, language])

  const featuredMovies = movies.slice(0, 5)
  const featuredMovie = featuredMovies[activeSlide]
  const outgoingMovie = previousSlide === null ? null : featuredMovies[previousSlide]

  useEffect(() => {
    const prefersReducedMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    if (isHeroPaused || featuredMovies.length < 2 || prefersReducedMotion) return undefined
    const interval = window.setInterval(() => {
      setPreviousSlide(activeSlide)
      setActiveSlide((activeSlide + 1) % featuredMovies.length)
    }, 5000)
    return () => window.clearInterval(interval)
  }, [activeSlide, featuredMovies.length, isHeroPaused])

  useEffect(() => {
    if (previousSlide === null) return undefined
    const timeout = window.setTimeout(() => setPreviousSlide(null), 900)
    return () => window.clearTimeout(timeout)
  }, [previousSlide])

  useEffect(() => {
    const grid = movieGridRef.current
    if (!grid || loading || error || movies.length === 0) return undefined
    if (typeof IntersectionObserver === 'undefined') {
      setVisibleMovieIds(new Set(movies.map((movie) => movie.id)))
      return undefined
    }

    const observer = new IntersectionObserver((entries) => {
      const visibleEntries = entries.filter((entry) => entry.isIntersecting)
      visibleEntries.forEach((entry) => observer.unobserve(entry.target))
      const visibleIds = visibleEntries
        .map((entry) => entry.target.getAttribute('data-movie-id'))
        .filter(Boolean)
      if (visibleIds.length > 0) {
        setVisibleMovieIds((currentIds) => {
          const nextIds = new Set(currentIds)
          visibleIds.forEach((id) => nextIds.add(id))
          return nextIds
        })
      }
    }, { threshold: 0.12 })

    grid.querySelectorAll('[data-movie-card]').forEach((card) => observer.observe(card))
    return () => observer.disconnect()
  }, [error, loading, movies])

  return (
    <div className="home-page space-y-14 text-slate-100">
      {featuredMovie ? (
        <section
          aria-label="Featured movies"
          aria-roledescription="carousel"
          className="hero-carousel film-grain relative left-1/2 -ml-[50vw] -mt-10 w-screen overflow-hidden bg-[#05070f]"
          onMouseEnter={() => setIsHeroPaused(true)}
          onMouseLeave={() => setIsHeroPaused(false)}
        >
          {outgoingMovie && (
            <div key={`outgoing-${outgoingMovie.id}`} aria-hidden="true" className="absolute inset-0 animate-hero-crossfade-out">
              <MoviePoster
                movie={outgoingMovie}
                className="h-full w-full scale-110 object-cover object-center opacity-50 blur-2xl"
                fallbackClassName="hidden"
              />
            </div>
          )}
          <div key={`backdrop-${featuredMovie.id}`} aria-hidden="true" className="absolute inset-0 animate-hero-crossfade-in">
            <MoviePoster
              movie={featuredMovie}
              className="h-full w-full scale-110 object-cover object-center opacity-50 blur-2xl"
              fallbackClassName="hidden"
            />
          </div>
          <div className="cinematic-spotlight pointer-events-none absolute inset-0" />
          <div aria-hidden="true" className="pointer-events-none absolute inset-0 bg-gradient-to-r from-[#05070f] via-[#05070f]/85 to-[#05070f]/25" />
          <div aria-hidden="true" className="pointer-events-none absolute inset-0 bg-gradient-to-b from-[#05070f]/20 via-transparent to-[#05070f]" />
          <div className="relative z-10 mx-auto grid min-h-[calc(100vh-4.5rem)] max-w-7xl grid-cols-1 items-center gap-8 px-5 pb-20 pt-10 lg:grid-cols-[1.05fr_0.95fr] lg:gap-16 lg:py-12">
            <div className="order-2 lg:order-1">
              <div key={`copy-${featuredMovie.id}`} className="hero-copy-in max-w-3xl space-y-5">
                <p className="text-sm font-bold uppercase tracking-[0.28em] text-rose-300">Featured movie</p>
                <h1 className="text-[clamp(2.6rem,6.8vw,6.5rem)] font-black leading-[0.95] tracking-tight text-white">
                  {featuredMovie.title}
                </h1>
                <div className="flex flex-wrap gap-2">
                  {[featuredMovie.language, featuredMovie.genre, `${featuredMovie.durationMins} min`].map((detail, index) => (
                    <span className="rounded-full border border-white/15 bg-white/10 px-3 py-1.5 text-sm font-semibold text-slate-100 backdrop-blur" key={`${index}-${detail}`}>
                      {detail}
                    </span>
                  ))}
                </div>
                <p className="line-clamp-3 max-w-2xl leading-7 text-slate-300">{featuredMovie.description}</p>
                <div className="flex flex-wrap gap-3 pt-2">
                  <Link className="rounded-full bg-[#ed174c] px-6 py-3 font-bold text-white shadow-[0_0_28px_rgba(237,23,76,0.4)] transition hover:bg-[#ff315f] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-slate-950" to={`/movies/${featuredMovie.id}`}>
                    Book tickets
                  </Link>
                  <Link className="rounded-full border border-white/30 bg-white/5 px-6 py-3 font-bold text-white backdrop-blur transition hover:border-white hover:bg-white/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-slate-950" to={`/movies/${featuredMovie.id}`}>
                    Details
                  </Link>
                </div>
              </div>
            </div>
            <div className="order-1 mx-auto w-full max-w-[16rem] lg:order-2 lg:max-w-[21rem]">
              <div key={`poster-${featuredMovie.id}`} className="hero-poster-in aspect-[2/3] overflow-hidden rounded-3xl border border-white/15 shadow-[0_24px_100px_rgba(0,0,0,0.65)]">
                <MoviePoster
                  movie={featuredMovie}
                  className="h-full w-full object-cover object-top"
                  fallbackClassName="flex h-full items-center justify-center bg-slate-900 p-6 text-center text-3xl font-black text-white"
                />
              </div>
            </div>
          </div>
          <div className="absolute bottom-6 left-1/2 z-20 flex -translate-x-1/2 items-center gap-2" aria-label="Choose featured movie">
            {featuredMovies.map((movie, index) => (
              <button
                aria-label={`Show ${movie.title}`}
                aria-pressed={index === activeSlide}
                className={`h-2.5 rounded-full transition-all duration-300 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white ${index === activeSlide ? 'w-8 bg-[#ed174c]' : 'w-2.5 bg-white/50 hover:bg-white'}`}
                key={movie.id}
                onClick={() => {
                  if (index !== activeSlide) {
                    setPreviousSlide(activeSlide)
                    setActiveSlide(index)
                  }
                }}
                type="button"
              />
            ))}
          </div>
        </section>
      ) : (
        <section className="relative left-1/2 -ml-[50vw] -mt-10 flex min-h-[60vh] w-screen items-center bg-[#05070f] px-5 text-white">
          <div className="mx-auto w-full max-w-7xl py-16">
            <p className="mb-4 text-sm font-bold uppercase tracking-[0.28em] text-rose-300">{loading ? 'Showly originals' : 'Now showing'}</p>
            <h1 className="max-w-3xl text-5xl font-black tracking-tight sm:text-7xl">{loading ? 'Discover your next favorite.' : 'The next great story is waiting.'}</h1>
            <p className="mt-5 max-w-xl leading-7 text-slate-300">
              {loading ? 'Finding the latest movies for your next big-screen experience…' : 'Try another search or language to find your next movie night.'}
            </p>
          </div>
        </section>
      )}

      <section id="now-showing" className="scroll-mt-24 space-y-6">
        <div>
          <p className="text-sm font-bold uppercase tracking-[0.2em] text-[#ed174c]">On the big screen</p>
          <h2 className="mt-2 text-3xl font-black text-white">Now showing</h2>
        </div>
        <div className="sticky top-[4.5rem] z-10 -mx-5 border-y border-white/10 bg-slate-950/75 px-5 py-3 shadow-xl backdrop-blur-xl">
          <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
            <label className="sr-only" htmlFor="movie-search">Search movies</label>
            <input
              id="movie-search"
              className="w-full rounded-full border border-white/10 bg-white/5 px-5 py-3 text-white placeholder:text-slate-400 focus:border-[#ed174c] focus:outline-none focus:ring-2 focus:ring-[#ed174c]/30 lg:max-w-sm"
              placeholder="Search movies…"
              value={title}
              onChange={(event) => setTitle(event.target.value)}
            />
            <div aria-label="Filter by language" className="flex gap-2 overflow-x-auto pb-1" role="group">
              {languages.map((option) => {
                const value = option === 'All languages' ? '' : option
                const selected = language === value
                return (
                  <button
                    aria-pressed={selected}
                    className={`shrink-0 rounded-full border px-4 py-2 text-sm font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#ed174c] ${selected ? 'border-[#ed174c] bg-[#ed174c] text-white' : 'border-white/15 bg-white/5 text-slate-300 hover:border-white/40 hover:text-white'}`}
                    key={option}
                    onClick={() => setLanguage(value)}
                    type="button"
                  >
                    {option}
                  </button>
                )
              })}
            </div>
          </div>
        </div>
        <ErrorMessage>{error}</ErrorMessage>
        {loading ? (
          <div role="status" aria-label="Loading movies">
            <span className="sr-only">Loading movies…</span>
            <div aria-hidden="true" className={movieGridClass}>
              {Array.from({ length: 8 }, (_, index) => (
                <div className="overflow-hidden rounded-2xl border border-white/10 bg-slate-900/70" key={index}>
                  <div className="skeleton-shimmer mx-2 mt-2 aspect-[2/3] rounded-xl" />
                  <div className="space-y-3 p-3 sm:p-5">
                    <div className="skeleton-shimmer h-5 w-3/4 rounded" />
                    <div className="skeleton-shimmer h-4 w-1/2 rounded" />
                  </div>
                </div>
              ))}
            </div>
          </div>
        ) : error ? null : movies.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-white/15 bg-white/5 p-10 text-center text-slate-300">
            We couldn’t find movies matching those filters. Try another title or choose a different language.
          </div>
        ) : (
          <>
            <section aria-labelledby="trending-title" className="space-y-4">
              <h3 id="trending-title" className="text-2xl font-black text-white">Trending now</h3>
              <div className="trending-scrollbar flex snap-x snap-mandatory gap-5 overflow-x-auto pb-3">
                {movies.slice(0, 5).map((movie, index) => (
                  <Link className="group relative min-w-[10rem] snap-start pl-7 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#ed174c] focus-visible:ring-offset-2 focus-visible:ring-offset-[#05070f] sm:min-w-[12rem]" key={movie.id} to={`/movies/${movie.id}`}>
                    <span className="absolute left-0 top-1/2 z-20 -translate-y-1/2 text-7xl font-black italic leading-none tracking-tighter text-white drop-shadow-[0_8px_24px_rgba(0,0,0,0.9)] sm:text-8xl">
                      {index + 1}
                    </span>
                    <div className="relative aspect-[2/3] overflow-hidden rounded-2xl border border-white/10 bg-slate-900 shadow-xl">
                      <MoviePoster
                        movie={movie}
                        className="h-full w-full object-cover object-top transition-transform duration-300 group-hover:scale-105"
                      />
                      <div aria-hidden="true" className="absolute inset-0 bg-gradient-to-t from-slate-950/80 via-transparent to-transparent" />
                    </div>
                    <p className="mt-2 truncate text-sm font-semibold text-slate-200">{movie.title}</p>
                  </Link>
                ))}
              </div>
            </section>
            <div className={movieGridClass} ref={movieGridRef}>
              {movies.map((movie, index) => (
                <Link
                  className={`movie-card group flex h-full flex-col overflow-hidden rounded-2xl border border-white/10 bg-slate-900/80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#ed174c] ${visibleMovieIds.has(movie.id) ? 'is-visible' : ''}`}
                  data-movie-card
                  data-movie-id={movie.id}
                  key={movie.id}
                  style={{ transitionDelay: `${(index % 4) * 80}ms` }}
                  to={`/movies/${movie.id}`}
                >
                  <div className="movie-card-poster relative m-2 aspect-[2/3] overflow-hidden rounded-xl bg-slate-950">
                    <MoviePoster
                      movie={movie}
                      className="h-full w-full rounded-xl object-cover object-top"
                      fallbackClassName="flex h-full items-center justify-center p-4 text-center text-xl font-black text-white"
                    />
                    <div aria-hidden="true" className="pointer-events-none absolute inset-0 bg-gradient-to-b from-slate-950/45 via-transparent to-slate-950/75" />
                    <span className="absolute left-2 top-2 rounded-full border border-white/10 bg-slate-950/75 px-2.5 py-1 text-[10px] font-bold text-white backdrop-blur sm:text-xs">{movie.language}</span>
                    <span className="absolute right-2 top-2 rounded-full border border-white/10 bg-slate-950/75 px-2.5 py-1 text-[10px] font-bold text-white backdrop-blur sm:text-xs">{movie.durationMins} min</span>
                    <span className="movie-card-cta absolute inset-x-3 bottom-3 translate-y-3 rounded-full bg-[#ed174c] px-3 py-2 text-center text-sm font-bold text-white opacity-0 shadow-[0_0_24px_rgba(237,23,76,0.4)]">
                      Book now
                    </span>
                  </div>
                  <div className="flex-1 space-y-2 p-3 sm:p-5">
                    <h3 className="text-lg font-bold text-white sm:text-xl">{movie.title}</h3>
                    <p className="text-sm text-slate-400">{movie.language} · {movie.genre} · {movie.durationMins} min</p>
                    {movie.releaseDate && (
                      <p className="text-sm text-slate-500">
                        Release date: {new Date(`${movie.releaseDate}T12:00:00`).toLocaleDateString('en-IN')}
                      </p>
                    )}
                  </div>
                </Link>
              ))}
            </div>
          </>
        )}
      </section>
    </div>
  )
}
