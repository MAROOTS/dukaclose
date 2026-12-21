import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { ShieldCheck } from 'lucide-react'

const TABS = [
    { to: '/platform', label: 'Clients', match: (path) => path === '/platform' || path.startsWith('/platform/clients') },
    { to: '/platform/plans', label: 'Plans' },
    { to: '/platform/settings', label: 'Settings' },
    { to: '/platform/history', label: 'History' },
]

/** The platform console: running Duka Close for other shops. Never shows any client's shop records. */
export default function PlatformLayout() {
    const { pathname } = useLocation()

    return (
        <div>
            <p className="no-print mb-3 inline-flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-forest-700">
                <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" /> Platform console
            </p>
            <nav aria-label="Platform" className="no-print -mx-5 mb-8 overflow-x-auto overflow-y-hidden border-b border-line px-5 lg:mx-0 lg:px-0">
                <ul className="-mb-px flex w-max gap-1">
                    {TABS.map((tab) => (
                        <li key={tab.to}>
                            <NavLink to={tab.to} end
                                     className={({ isActive }) =>
                                         `block whitespace-nowrap border-b-2 px-3 py-3 text-sm font-medium ${
                                             (tab.match ? tab.match(pathname) : isActive)
                                                 ? 'border-forest-600 text-forest-700'
                                                 : 'border-transparent text-ink-soft hover:text-ink'
                                         }`}>
                                {tab.label}
                            </NavLink>
                        </li>
                    ))}
                </ul>
            </nav>
            <Outlet />
        </div>
    )
}
