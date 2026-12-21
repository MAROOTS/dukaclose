import { useEffect } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { ShieldCheck } from 'lucide-react'
import { useGet } from '../hooks/useGet'

/** Fired by the client page after approving or declining, so the count on the Clients tab catches up at once. */
export const WAITING_EVENT = 'duka:waiting'

const TABS = [
    { to: '/platform', label: 'Clients', match: (path) => path === '/platform' || path.startsWith('/platform/clients') },
    { to: '/platform/plans', label: 'Plans' },
    { to: '/platform/settings', label: 'Settings' },
    { to: '/platform/history', label: 'History' },
]

/** The platform console: running Duka Close for other shops. Never shows any client's shop records. */
export default function PlatformLayout() {
    const { pathname } = useLocation()
    // how many signups wait for you, checked again on every page of the console
    const waiting = useGet('/platform/clients/waiting')
    const { reload } = waiting
    useEffect(() => {
        reload()
    }, [pathname, reload])
    useEffect(() => {
        window.addEventListener(WAITING_EVENT, reload)
        return () => window.removeEventListener(WAITING_EVENT, reload)
    }, [reload])
    const waitingCount = waiting.data?.count ?? 0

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
                                {tab.to === '/platform' && waitingCount > 0 && (
                                    <span className="ml-2 inline-flex min-w-5 items-center justify-center rounded-full bg-brass-500 px-1.5 text-xs font-semibold text-ink">
                                        {waitingCount}<span className="sr-only"> waiting</span>
                                    </span>
                                )}
                            </NavLink>
                        </li>
                    ))}
                </ul>
            </nav>
            <Outlet />
        </div>
    )
}
