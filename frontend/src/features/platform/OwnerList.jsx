import { useState } from 'react'
import { KeyRound, Phone } from 'lucide-react'
import api from '../../api/client'
import { suggestPassword } from '../../lib/password'
import { formatPhone } from '../../lib/phone'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Notice from '../../ui/Notice'
import PasswordField from '../../ui/PasswordField'

function OwnerRow({ businessId, owner, busy, run }) {
    const [open, setOpen] = useState(false)
    const [password, setPassword] = useState(() => suggestPassword())
    const [error, setError] = useState('')
    const [done, setDone] = useState('')

    async function submit(event) {
        event.preventDefault()
        setError('')
        setDone('')
        if (password.length < 8) return setError('The temporary password needs at least 8 characters.')
        const result = await run(
            () => api.post(`/platform/clients/${businessId}/owners/${owner.userId}/reset-password`, { newPassword: password }),
            null)
        if (result.ok) {
            setDone(`${owner.displayName}'s temporary password is ${password}. They are signed out everywhere and must `
                + 'choose their own at the next sign-in.')
            setOpen(false)
            setPassword(suggestPassword())
        } else if (result.message) {
            setError(result.message)
        }
    }

    return (
        <li className="py-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0">
                    <p className="break-words font-medium">{owner.displayName}</p>
                    <a href={`tel:${owner.phone}`} className="mt-0.5 inline-flex items-center gap-1.5 text-sm text-forest-700 hover:underline">
                        <Phone className="h-3.5 w-3.5" aria-hidden="true" /> {formatPhone(owner.phone)}
                    </a>
                    {owner.mustChangePassword && (
                        <p className="mt-1 text-xs font-medium text-ink-soft">Temporary password not changed yet</p>
                    )}
                </div>
                <button type="button" disabled={busy} onClick={() => { setOpen(!open); setDone(''); setError('') }}
                        className="inline-flex h-10 items-center gap-2 rounded-xl px-3 text-sm font-semibold text-forest-700 transition-colors hover:bg-forest-50 disabled:opacity-50">
                    <KeyRound className="h-4 w-4" aria-hidden="true" /> Reset password
                </button>
            </div>
            {open && (
                <form onSubmit={submit} className="mt-3 space-y-4 rounded-2xl border border-forest-100 bg-forest-50/40 p-4 sm:p-5">
                    <PasswordField id={`owner-pw-${owner.userId}`} label="New temporary password" value={password} onChange={setPassword}
                                   hint="Tell them in person or by phone. They will choose their own at the next sign-in." />
                    <div className="flex gap-3">
                        <Button type="submit" loading={busy}>Reset password</Button>
                        <Button type="button" variant="quiet" onClick={() => setOpen(false)}>Cancel</Button>
                    </div>
                </form>
            )}
            {error && <div className="mt-3"><Alert>{error}</Alert></div>}
            {done && <div className="mt-3"><Notice>{done}</Notice></div>}
        </li>
    )
}

/** The client's owners: who to call, and a way back in for one who forgot their password. */
export default function OwnerList({ client, busy, run }) {
    if (client.owners.length === 0) return <p className="border-y border-line py-6 text-ink-soft">No active owner.</p>
    return (
        <ul className="divide-y divide-line border-y border-line">
            {client.owners.map((o) => (
                <OwnerRow key={o.userId} businessId={client.summary.businessId} owner={o} busy={busy} run={run} />
            ))}
        </ul>
    )
}
