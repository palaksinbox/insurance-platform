import { NavLink, Outlet } from 'react-router'

const NAV = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/quotes/new', label: 'New quote', end: false },
  { to: '/policies', label: 'Policies', end: false },
  { to: '/claims', label: 'Claims', end: false },
]

export function Layout() {
  return (
    <div className="shell">
      <nav className="sidebar" aria-label="Main">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">C</span>
          Cover
        </div>
        {NAV.map((item) => (
          <NavLink key={item.to} to={item.to} end={item.end}
                   className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            {item.label}
          </NavLink>
        ))}
      </nav>
      <main className="main">
        <Outlet />
      </main>
    </div>
  )
}
