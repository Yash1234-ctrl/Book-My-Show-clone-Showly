import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext.jsx'

export default function SiteLayout() {
  const { user, logout } = useAuth()
  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-20 border-b border-white/10 bg-slate-950/75 backdrop-blur-xl">
        <nav className="mx-auto flex max-w-7xl items-center justify-between gap-5 px-5 py-4">
          <Link className="rounded-sm text-2xl font-black tracking-tight text-[#ed174c] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#ed174c]" to="/">
            showly<span className="text-white">.</span>
          </Link>
          <div className="flex items-center gap-5 text-sm font-semibold">
            <NavLink className="nav-link" to="/" end>Movies</NavLink>
            {user ? (
              <>
                <NavLink className="nav-link hidden sm:inline" to="/bookings">My bookings</NavLink>
                {user.role === 'ADMIN' && <NavLink className="nav-link" to="/admin">Admin</NavLink>}
                <span className="hidden text-slate-500 md:inline">Hi, {user.name}</span>
                <button className="nav-link" onClick={logout}>Sign out</button>
              </>
            ) : (
              <>
                <NavLink className="nav-link" to="/login">Log in</NavLink>
                <Link className="rounded-full bg-[#ed174c] px-4 py-2 text-white hover:bg-[#ff315f] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white" to="/register">
                  Join Showly
                </Link>
              </>
            )}
          </div>
        </nav>
      </header>
      <main className="mx-auto min-h-[calc(100vh-140px)] max-w-7xl px-5 py-10">
        <Outlet />
      </main>
      <footer className="border-t border-stone-200 px-5 py-6 text-center text-sm text-slate-500">
        A better seat for every story.
      </footer>
    </div>
  )
}
