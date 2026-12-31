import { useState } from 'react'
import { ChevronRight, KeyRound, LogOut } from 'lucide-react'
import { Link } from 'react-router-dom'
import { errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { navFor } from '../layout/nav'
import Alert from '../ui/Alert'

const row = 'flex w-full items-center gap-4 py-4 text-left transition-colors hover:bg-ink/[0.03] focus-visible:outline-2 focus-visible:outline-offset-[-2px] focus-visible:outline-forest-600'

function Words({ label, hint }) {
    return (
        <span className="min-w-0 flex-1">
            <span className="block font-medium">{label}</span>
            {hint && <span className="block text-sm text-ink-soft">{hint}</span>}
        </span>
    )
}

/** The phone's way to everything that is not in the bottom bar. Laptops have it all in the side menu. */
export default function MorePage() {
    const auth = useAuth()
    const [error, setError] = useState('')
    const { items } = navFor(auth)

    async function handleLogout() {
        setError('')
        try {
            await auth.logout()
        } catch (err) {
            setError(errorMessage(err, 'Could not log out. Please try again.'))
        }
    }

    return (
        <div>
            <h1 className="font-display text-4xl font-medium tracking-tight">More</h1>
            <p className="mt-2 text-ink-soft">Signed in as {auth.me.user.displayName}</p>
            {error && <div className="mt-6"><Alert>{error}</Alert></div>}

            <ul className="mt-6 divide-y divide-line border-y border-line">
                {items.filter((item) => !item.tab).map(({ to, label, hint, icon: Icon }) => (
                    <li key={to}>
                        <Link to={to} className={row}>
                            <Icon className="h-5 w-5 shrink-0 text-forest-700" aria-hidden="true" />
                            <Words label={label} hint={hint} />
                            <ChevronRight className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden="true" />
                        </Link>
                    </li>
                ))}
            </ul>

            <ul className="mt-8 divide-y divide-line border-y border-line">
                <li>
                    <Link to="/account/password" className={row}>
                        <KeyRound className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden="true" />
                        <Words label="Change password" />
                    </Link>
                </li>
                <li>
                    <button type="button" onClick={handleLogout} className={row}>
                        <LogOut className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden="true" />
                        <Words label="Log out" />
                    </button>
                </li>
            </ul>
        </div>
    )
}
