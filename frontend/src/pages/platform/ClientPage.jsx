import { useState } from 'react'
import { useLocation, useParams } from 'react-router-dom'
import { CalendarPlus, Layers, Power, Wallet } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { PaymentForm, PlanForm, SwitchOffForm, TrialForm } from '../../features/platform/ClientActions'
import EventList from '../../features/platform/EventList'
import { WAITING_EVENT } from '../../layout/PlatformLayout'
import NotesForm from '../../features/platform/NotesForm'
import OwnerList from '../../features/platform/OwnerList'
import StateBadge from '../../features/platform/StateBadge'
import { useGet } from '../../hooks/useGet'
import { formatBusinessDate, formatDateTime } from '../../lib/dates'
import { formatKsh } from '../../lib/money'
import { METHODS, shopUse, standing } from '../../lib/platform'
import { formatPhone } from '../../lib/phone'
import Alert from '../../ui/Alert'
import BackLink from '../../ui/BackLink'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import Spinner from '../../ui/Spinner'

const SOURCES = { ADMIN: 'added by you', SELF: 'signed up themselves', LEGACY: 'from before the platform' }

const actionButton =
    'inline-flex h-11 items-center gap-2 rounded-xl border px-4 text-sm font-semibold transition-colors disabled:opacity-50'

function Fact({ label, children }) {
    return (
        <div className="min-w-0">
            <dt className="text-sm text-ink-soft">{label}</dt>
            <dd className="mt-0.5 break-words font-medium">{children}</dd>
        </div>
    )
}

function Section({ title, children }) {
    return (
        <section className="mt-12">
            <h2 className="mb-4 font-display text-2xl font-medium">{title}</h2>
            {children}
        </section>
    )
}

/** One client: where they stand, everything you can do for them, and their history with you. */
export default function ClientPage() {
    const { businessId } = useParams()
    const location = useLocation()
    const detail = useGet(`/platform/clients/${businessId}`)
    const plans = useGet('/platform/plans')
    const settings = useGet('/platform/settings')
    const events = useGet('/platform/events', { businessId, limit: 50 })
    const [panel, setPanel] = useState(null)        // payment | trial | plan | off | decline
    const [declineReason, setDeclineReason] = useState('')
    const [declineError, setDeclineError] = useState('')
    const [busy, setBusy] = useState(false)
    const [error, setError] = useState('')
    const [notice, setNotice] = useState('')

    const handoff = location.state?.handoff
    const client = detail.data
    const graceDays = settings.data ? Number(settings.data.grace_days) : undefined

    /**
     * Sends one change, then reloads the page. success: the message to show, or a function of the response body
     * that gives it. With success null the caller shows its own messages, from what this resolves to: { ok, message }.
     */
    async function run(request, success) {
        if (busy) return { ok: false }
        setBusy(true)
        setError('')
        setNotice('')
        try {
            const { data } = await request()
            setPanel(null)
            if (success) setNotice(typeof success === 'function' ? success(data) : success)
            await Promise.all([detail.reload(), events.reload()])
            return { ok: true }
        } catch (err) {
            const message = errorMessage(err, 'Could not do that. Nothing was changed.')
            if (success !== null) setError(message)
            return { ok: false, message }
        } finally {
            setBusy(false)
        }
    }

    function toggle(name) {
        setError('')
        setNotice('')
        setPanel(panel === name ? null : name)
    }

    if (detail.error && !client) return <div><BackLink to="/platform">All clients</BackLink><div className="mt-6"><Alert>{detail.error}</Alert></div></div>
    if (!client) return <Spinner />

    const s = client.summary
    const switchedOff = s.state === 'SUSPENDED' || s.state === 'CANCELLED'
    const forms = { client, plans: plans.data, graceDays, busy, run, onCancel: () => setPanel(null) }

    return (
        <div>
            <BackLink to="/platform">All clients</BackLink>

            <div className="mt-4 flex flex-wrap items-start justify-between gap-3">
                <h1 className="min-w-0 break-words font-display text-4xl font-medium tracking-tight">{s.name}</h1>
                <StateBadge state={s.state} billingExempt={s.billingExempt} />
            </div>
            {standing(s) && <p className="mt-2 text-ink-soft">{standing(s)}</p>}

            {handoff && (
                <div className="mt-6">
                    <Notice>
                        {handoff.name} can sign in with {formatPhone(handoff.phone)} and the temporary password{' '}
                        <strong className="font-semibold tracking-wide">{handoff.password}</strong>. They will choose their own
                        password the first time.
                    </Notice>
                </div>
            )}

            {s.state === 'PENDING' && (
                <div className="mt-6 space-y-4 rounded-2xl border border-brass-500/40 bg-brass-500/10 p-4 sm:p-5">
                    <p className="text-sm">
                        {s.name} signed up and is waiting for you. Call {s.ownerName ?? 'the owner'}
                        {s.ownerPhone ? ` on ${formatPhone(s.ownerPhone)}` : ''} first if you want to. Approving starts
                        their {settings.data ? `${settings.data.trial_days}-day ` : ''}free trial today.
                    </p>
                    <div className="flex flex-wrap gap-3">
                        <Button loading={busy && panel !== 'decline'} disabled={busy}
                                onClick={() => run(() => api.post(`/platform/clients/${businessId}/approve`),
                                    (body) => {
                                        window.dispatchEvent(new Event(WAITING_EVENT))
                                        return `Approved. Their trial runs to ${formatBusinessDate(body.summary.trialEndsOn)}.`
                                    })}>
                            Approve
                        </Button>
                        <button type="button" disabled={busy} onClick={() => toggle('decline')}
                                className={`${actionButton} ${panel === 'decline' ? 'border-ledger bg-ledger-50 text-ledger-700' : 'border-line-strong text-ledger hover:bg-ledger-50'}`}>
                            Decline
                        </button>
                    </div>
                    {panel === 'decline' && (
                        <form className="space-y-4 border-t border-brass-500/30 pt-4" onSubmit={(event) => {
                            event.preventDefault()
                            setDeclineError('')
                            if (!declineReason.trim()) return setDeclineError('Write why, for the history.')
                            run(() => api.post(`/platform/clients/${businessId}/decline`, { reason: declineReason.trim() }),
                                () => {
                                    window.dispatchEvent(new Event(WAITING_EVENT))
                                    return `Declined.${s.ownerPhone ? ` ${formatPhone(s.ownerPhone)} is free to sign up again.` : ''}`
                                })
                        }}>
                            <p className="text-sm text-ink-soft">
                                For a made-up shop, or someone else's phone number. {s.name} is closed and{' '}
                                {s.ownerName ?? 'the owner'} cannot sign in. Their phone number is set free, so the real
                                person with that number can still sign up. This cannot be undone.
                            </p>
                            <Field id="decline-reason" label="Why" maxLength={200} value={declineReason}
                                   onChange={(e) => { setDeclineReason(e.target.value); setDeclineError('') }} />
                            {declineError && <Alert>{declineError}</Alert>}
                            <div className="flex flex-wrap gap-3">
                                <Button type="submit" variant="danger" loading={busy}>Yes, decline</Button>
                                <Button type="button" variant="quiet" disabled={busy} onClick={() => setPanel(null)}>Keep waiting</Button>
                            </div>
                        </form>
                    )}
                </div>
            )}

            <dl className="mt-8 grid grid-cols-2 gap-x-6 gap-y-5 rounded-2xl border border-line bg-surface p-5 sm:grid-cols-3">
                <Fact label="Plan">{s.planName}</Fact>
                <Fact label="Shops">{shopUse(s.shopCount, s.maxShops)}</Fact>
                <Fact label="Billing">{s.billingExempt ? 'Never billed' : 'Billed'}</Fact>
                <Fact label="Trial ends">{s.trialEndsOn ? formatBusinessDate(s.trialEndsOn) : 'No trial'}</Fact>
                <Fact label="Paid until">{s.paidUntil ? formatBusinessDate(s.paidUntil) : 'Never paid'}</Fact>
                <Fact label="Joined">{formatDateTime(s.createdAt)}, {SOURCES[s.signupSource] ?? s.signupSource}</Fact>
            </dl>

            <div className="no-print mt-6 flex flex-wrap gap-2">
                <button type="button" disabled={busy} onClick={() => toggle('payment')}
                        className={`${actionButton} ${panel === 'payment' ? 'border-forest-600 bg-forest-50 text-forest-800' : 'border-line-strong text-ink hover:bg-ink/5'}`}>
                    <Wallet className="h-4 w-4" aria-hidden="true" /> Record payment
                </button>
                <button type="button" disabled={busy} onClick={() => toggle('trial')}
                        className={`${actionButton} ${panel === 'trial' ? 'border-forest-600 bg-forest-50 text-forest-800' : 'border-line-strong text-ink hover:bg-ink/5'}`}>
                    <CalendarPlus className="h-4 w-4" aria-hidden="true" /> Extend trial
                </button>
                <button type="button" disabled={busy} onClick={() => toggle('plan')}
                        className={`${actionButton} ${panel === 'plan' ? 'border-forest-600 bg-forest-50 text-forest-800' : 'border-line-strong text-ink hover:bg-ink/5'}`}>
                    <Layers className="h-4 w-4" aria-hidden="true" /> Change plan
                </button>
                {switchedOff && client.owners.length === 0 ? null : switchedOff ? (
                    <button type="button" disabled={busy}
                            onClick={() => run(() => api.post(`/platform/clients/${businessId}/reactivate`),
                                (body) => `Switched back on. They are now: ${(standing(body.summary) || 'never billed').toLowerCase()}.`)}
                            className={`${actionButton} border-forest-600 text-forest-700 hover:bg-forest-50`}>
                        <Power className="h-4 w-4" aria-hidden="true" /> Switch back on
                    </button>
                ) : (
                    <button type="button" disabled={busy} onClick={() => toggle('off')}
                            className={`${actionButton} ${panel === 'off' ? 'border-ledger bg-ledger-50 text-ledger-700' : 'border-line-strong text-ledger hover:bg-ledger-50'}`}>
                        <Power className="h-4 w-4" aria-hidden="true" /> Switch off
                    </button>
                )}
            </div>

            <div className="mt-4 space-y-4">
                {panel === 'payment' && <PaymentForm key="payment" {...forms} />}
                {panel === 'trial' && <TrialForm key="trial" {...forms} />}
                {panel === 'plan' && <PlanForm key="plan" {...forms} />}
                {panel === 'off' && <SwitchOffForm key="off" {...forms} />}
                {error && <Alert>{error}</Alert>}
                {notice && <Notice>{notice}</Notice>}
            </div>

            <Section title="Owners">
                <OwnerList client={client} busy={busy} run={run} />
            </Section>

            <Section title="Shops">
                {client.shops.length === 0 ? (
                    <p className="border-y border-line py-6 text-ink-soft">No shops yet.</p>
                ) : (
                    <ul className="divide-y divide-line border-y border-line">
                        {client.shops.map((shop) => (
                            <li key={shop.id} className="flex items-center justify-between gap-4 py-3">
                                <span className="min-w-0 break-words font-medium">{shop.name}</span>
                                {!shop.active && <span className="shrink-0 text-sm text-ink-soft">Closed</span>}
                            </li>
                        ))}
                    </ul>
                )}
                <p className="mt-3 text-sm text-ink-faint">
                    You see only shop names. Their sales, stock, deni and closes are theirs alone.
                </p>
            </Section>

            <Section title="Payments">
                {client.payments.length === 0 ? (
                    <p className="border-y border-line py-6 text-ink-soft">No payments yet.</p>
                ) : (
                    <ul className="divide-y divide-line border-y border-line">
                        {client.payments.map((p) => (
                            <li key={p.id} className="flex items-start justify-between gap-4 py-4">
                                <span className="min-w-0">
                                    <span className="block font-medium">
                                        {formatBusinessDate(p.periodFrom)} to {formatBusinessDate(p.periodTo)}
                                    </span>
                                    <span className="block text-sm text-ink-soft">
                                        {METHODS.find((m) => m.value === p.method)?.label ?? p.method}
                                        {p.reference ? ` ${p.reference}` : ''}, recorded {formatDateTime(p.createdAt)} by {p.recordedBy}
                                    </span>
                                    {p.note && <span className="block text-sm text-ink-soft">{p.note}</span>}
                                </span>
                                <span className="shrink-0 font-medium tabular-nums">{formatKsh(p.amountMinor)}</span>
                            </li>
                        ))}
                    </ul>
                )}
            </Section>

            <Section title="Notes">
                <NotesForm key={client.notes ?? ''} client={client} busy={busy} run={run} />
            </Section>

            <Section title="History">
                {events.error && <Alert>{events.error}</Alert>}
                {events.data && <EventList events={events.data} empty="Nothing recorded for this client yet." />}
            </Section>
        </div>
    )
}
