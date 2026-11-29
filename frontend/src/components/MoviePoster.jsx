import { useState } from 'react'

export default function MoviePoster({
  movie,
  fallbackClassName = '',
  className = 'h-full w-full rounded-lg object-contain',
}) {
  const [failedSource, setFailedSource] = useState('')
  const posterUrl = movie.posterUrl
  const isAllowedSource = typeof posterUrl === 'string'
    && (posterUrl.startsWith('/') || /^https?:\/\//i.test(posterUrl))
  const hasUsablePoster = isAllowedSource && failedSource !== posterUrl

  if (!hasUsablePoster) {
    return <span className={fallbackClassName}>{movie.title}</span>
  }

  return (
    <img
      className={className}
      src={posterUrl}
      alt={`${movie.title} poster`}
      onError={() => setFailedSource(posterUrl)}
    />
  )
}
