import { useState } from 'react'
import { LogOut } from 'lucide-react'
import api, { errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import Alert from '../ui/Alert'
import Button from '../ui/Button'
import Field from '../ui/Field'
import Logo from '../ui/Logo'
import Notice from '../ui/Notice'

function Form({ forced }) {
    const { refresh } = useAuth()
    const [current, setCurrent] = useState('')
    const [next, setNext] = useState('')
    const [confirm, setConfirm] = useState('')
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState(false)

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone(false)

        if (next.length < 8) return setError('Use at least 8 characters.')
        if (next !== confirm) return setError('The two new passwords do not match.')
        if (next === current) return setError('Choose a password you have not just used.')

        setSubmitting(true)
        try {
            await api.post('/auth/change-password', { currentPassword: current, newPassword: next })
            setCurrent('')
            setNext('')
            setConfirm('')
            setDone(true)
            await refresh() // when this was forced, the app now opens normally
        } catch (err) {
            setError(errorMessage(err, 'Could not change the password. Nothing was changed.'))
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-5">
            <Field id="pw-current" label={forced ? 'Temporary password' : 'Current password'} type="password"
                   autoComplete="current-password" required value={current} onChange={(e) => setCurrent(e.target.value)} />
            <Field id="pw-new" label="New password" type="password" autoComplete="new-password" required
                   hint="At least 8 characters. Not a common password, and not your phone number."
                   value={next} onChange={(e) => setNext(e.target.value)} />
            <Field id="pw-confirm" label="New password again" type="password" autoComplete="new-password" required
                   value={confirm} onChange={(e) => setConfirm(e.target.value)} />
            {error && <Alert>{error}</Alert>}
            {done && !forced && <Notice>Password changed. Your other devices have been signed out.</Notice>}
            <Button type="submit" loading={submitting} className="w-full sm:w-auto">Change password</Button>
        </form>
    )
}

export default function ChangePasswordPage({ standalone = false }) {
    const { logout } = useAuth()

    if (standalone) {
        return (
            <div className="flex min-h-dvh items-center justify-center px-5 py-12">
                <div className="w-full max-w-sm">
                    <Logo size={40} />
                    <h1 className="mt-6 font-display text-4xl font-medium tracking-tight">Choose your own password</h1>
                    <p className="mt-2 text-ink-soft">
                        You are using a temporary password. Pick one only you know before you start.
                    </p>
                    <div className="mt-8"><Form forced /></div>
                    <button type="button" onClick={() => logout()}
                            className="mt-6 inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium text-ink-soft hover:bg-ink/5">
                        <LogOut className="h-4 w-4" aria-hidden="true" /> Log out
                    </button>
                </div>
            </div>
        )
    }

    return (
        <div>
            <h1 className="font-display text-4xl font-medium tracking-tight">Change password</h1>
            <p className="mt-2 text-ink-soft">Changing it signs you out of every other device.</p>
            <div className="mt-8 max-w-sm"><Form forced={false} /></div>
        </div>
    )
}