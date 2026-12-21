import { useState } from 'react'
import { Clock, LogOut, RefreshCw } from 'lucide-react'
import { useAuth } from '../../auth/AuthContext'
import { errorMessage } from '../../api/client'
import { firstName } from '../../lib/names'
import { formatPhone } from '../../lib/phone'
import { SUPPORT_PHONE } from '../../lib/subscription'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Logo from '../../ui/Logo'

/** All a new signup sees until they are approved: what happens next, and a way to check again. */
export default function WaitingScreen({ business, checking, onCheck }) {
    const { me, logout } = useAuth()
    const [checked, setChecked] = useState(false)
    const [error, setError] = useState('')

    async function check() {
        setError('')
        await onCheck()
        setChecked(true)            // still here means still waiting; approval swaps this screen for the app
    }

    async function handleLogout() {
        setError('')
        try {
            await logout()
        } catch (err) {
            setError(errorMessage(err, 'Could not log out. Please try again.'))
        }
    }

    return (
        <div className="flex min-h-dvh items-center justify-center bg-paper px-5 py-12">
            <div className="w-full max-w-md">
                <div className="flex items-center gap-3">
                    <Logo size={34} />
                    <span className="font-display text-xl font-medium">Duka Close</span>
                </div>

                <div className="mt-10 rounded-2xl border border-line bg-surface p-6 shadow-sm sm:p-8">
                    <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-brass-500/15 text-ink">
                        <Clock className="h-6 w-6" aria-hidden="true" />
                    </span>
                    <h1 className="mt-5 font-display text-3xl font-medium tracking-tight">
                        Asante, {firstName(me.user.displayName)}
                    </h1>
                    <p className="mt-3 text-ink-soft">
                        <strong className="font-semibold text-ink">{business.name}</strong> is waiting for approval. We will call
                        you on <strong className="whitespace-nowrap font-semibold text-ink">{formatPhone(me.user.loginIdentifier)}</strong>{' '}
                        soon to say hello and set you up.
                    </p>
                    <p className="mt-3 text-ink-soft">
                        Once you are approved, your free trial starts and you can add your shop, your stock and your cashiers.
                    </p>

                    {checked && !checking && (
                        <p role="status" className="mt-5 text-sm font-medium text-ink">Still waiting. We will call you soon.</p>
                    )}
                    {error && <div className="mt-5"><Alert>{error}</Alert></div>}

                    <div className="mt-6 flex flex-wrap gap-3">
                        <Button onClick={check} loading={checking}>
                            <RefreshCw className="h-4 w-4" aria-hidden="true" /> Check again
                        </Button>
                        <Button variant="quiet" onClick={handleLogout} className="border border-line-strong">
                            <LogOut className="h-4 w-4" aria-hidden="true" /> Log out
                        </Button>
                    </div>
                </div>

                {SUPPORT_PHONE && (
                    <p className="mt-6 text-sm text-ink-soft">
                        Questions? Call or WhatsApp{' '}
                        <a href={`tel:${SUPPORT_PHONE}`} className="font-medium text-forest-700 hover:underline">{SUPPORT_PHONE}</a>.
                    </p>
                )}
            </div>
        </div>
    )
}
