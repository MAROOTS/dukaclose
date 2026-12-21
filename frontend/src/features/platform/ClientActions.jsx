import { useState } from 'react'
import api from '../../api/client'
import { addDays, formatBusinessDate } from '../../lib/dates'
import { formatKsh, minorToInput, parseKshToMinor } from '../../lib/money'
import { METHODS, paymentPeriod, shopUse, titleCase, todayInNairobi } from '../../lib/platform'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field, { SelectField } from '../../ui/Field'
import Segmented from '../../ui/Segmented'

/*
 * The forms behind the buttons on a client's page. Each one gets:
 *   run(request, success): sends the request, then shows success(responseBody) and reloads the page
 *   busy: a request is on its way
 *   onCancel: closes the form
 */

const panel = 'space-y-5 rounded-2xl border border-forest-100 bg-forest-50/40 p-4 sm:p-5'

function Actions({ busy, label, onCancel, variant = 'primary' }) {
    return (
        <div className="flex flex-wrap gap-3">
            <Button type="submit" variant={variant} loading={busy}>{label}</Button>
            <Button type="button" variant="quiet" onClick={onCancel}>Cancel</Button>
        </div>
    )
}

const MONTHS = [1, 3, 6, 12].map((m) => ({ value: m, label: m === 1 ? '1 month' : `${m} months` }))

export function PaymentForm({ client, plans, graceDays, busy, run, onCancel }) {
    const summary = client.summary
    const price = plans?.find((p) => p.code === summary.planCode)?.monthlyPriceMinor ?? null
    const [months, setMonths] = useState(1)
    const [amount, setAmount] = useState(price ? minorToInput(price) : '')
    const [amountTyped, setAmountTyped] = useState(false)
    const [method, setMethod] = useState('MPESA')
    const [reference, setReference] = useState('')
    const [note, setNote] = useState('')
    const [error, setError] = useState('')

    const period = paymentPeriod(summary, months, todayInNairobi(), graceDays ?? 7)

    function chooseMonths(value) {
        setMonths(value)
        if (!amountTyped && price) setAmount(minorToInput(price * value))   // follow the plan price until typed over
    }

    function submit(event) {
        event.preventDefault()
        setError('')
        const amountMinor = parseKshToMinor(amount)
        if (!amountMinor) return setError('Enter the amount paid, like 1500.')
        const ref = reference.trim()
        if (method === 'MPESA' && ref.length < 8) return setError('Enter the M-Pesa code from the payment message, like SJK1AB2CDE.')
        run(() => api.post(`/platform/clients/${summary.businessId}/payments`, {
            amountMinor, method, reference: ref || null, months, note: note.trim() || null,
        }), (body) => {
            const p = body.payments[0]
            return `${formatKsh(amountMinor)} recorded. It covers ${formatBusinessDate(p.periodFrom)} to ${formatBusinessDate(p.periodTo)}.`
        })
    }

    return (
        <form onSubmit={submit} className={panel}>
            <h3 className="font-semibold">Record a payment</h3>
            <div>
                <p className="mb-1.5 text-sm font-medium">Paid for</p>
                <Segmented label="Paid for" options={MONTHS} value={months} onChange={chooseMonths} />
            </div>
            <Field id="pay-amount" label="Amount (KSh)" inputMode="decimal" value={amount}
                   hint={price ? `${summary.planName} plan: ${formatKsh(price)} a month.` : 'This plan has no price set yet.'}
                   onChange={(e) => { setAmount(e.target.value); setAmountTyped(true) }} />
            <div>
                <p className="mb-1.5 text-sm font-medium">Paid by</p>
                <Segmented label="Paid by" options={METHODS} value={method} onChange={setMethod} />
            </div>
            <Field id="pay-reference" label={method === 'MPESA' ? 'M-Pesa code' : 'Reference (optional)'} maxLength={40}
                   value={reference} onChange={(e) => setReference(e.target.value)} autoComplete="off"
                   placeholder={method === 'MPESA' ? 'SJK1AB2CDE' : ''} />
            <Field id="pay-note" label="Note (optional)" maxLength={200} value={note} onChange={(e) => setNote(e.target.value)} />
            <p className="text-sm text-ink-soft">
                This should cover <span className="font-medium text-ink">{formatBusinessDate(period.from)}</span> to{' '}
                <span className="font-medium text-ink">{formatBusinessDate(period.to)}</span>: paid time starts the day after
                their current time ends, or today if they are already read-only.
            </p>
            {error && <Alert>{error}</Alert>}
            <Actions busy={busy} label="Record payment" onCancel={onCancel} />
        </form>
    )
}

export function TrialForm({ client, busy, run, onCancel }) {
    const summary = client.summary
    const [days, setDays] = useState('7')
    const [error, setError] = useState('')
    const today = todayInNairobi()
    const base = summary.trialEndsOn && summary.trialEndsOn >= today ? summary.trialEndsOn : today
    const n = Number(days)
    const valid = Number.isInteger(n) && n >= 1 && n <= 90

    function submit(event) {
        event.preventDefault()
        setError('')
        if (!valid) return setError('Enter a number of days from 1 to 90.')
        run(() => api.post(`/platform/clients/${summary.businessId}/trial-extensions`, { days: n }),
            (body) => `The trial now ends on ${formatBusinessDate(body.summary.trialEndsOn)}.`)
    }

    return (
        <form onSubmit={submit} className={panel}>
            <h3 className="font-semibold">Extend the trial</h3>
            <Field id="trial-days" label="Days to add" type="number" inputMode="numeric" min={1} max={90}
                   value={days} onChange={(e) => setDays(e.target.value)}
                   hint={summary.trialEndsOn && summary.trialEndsOn >= today
                       ? `Added to the current trial, which ends ${formatBusinessDate(summary.trialEndsOn)}.`
                       : 'Their trial is over, so the days count from today.'} />
            {valid && <p className="text-sm text-ink-soft">The trial will end on <span className="font-medium text-ink">{formatBusinessDate(addDays(base, n))}</span>.</p>}
            {error && <Alert>{error}</Alert>}
            <Actions busy={busy} label="Extend trial" onCancel={onCancel} />
        </form>
    )
}

export function PlanForm({ client, plans, busy, run, onCancel }) {
    const summary = client.summary
    const choices = (plans ?? []).filter((p) => p.active || p.code === summary.planCode)
    const [code, setCode] = useState(summary.planCode)
    const chosen = choices.find((p) => p.code === code)
    const tooSmall = chosen && chosen.maxShops !== null && summary.shopCount > chosen.maxShops

    function submit(event) {
        event.preventDefault()
        if (tooSmall || code === summary.planCode) return
        run(() => api.put(`/platform/clients/${summary.businessId}/plan`, { planCode: code }),
            (body) => `Moved to the ${body.summary.planName} plan.`)
    }

    return (
        <form onSubmit={submit} className={panel}>
            <h3 className="font-semibold">Change plan</h3>
            <SelectField id="plan-code" label="Plan" value={code} onChange={(e) => setCode(e.target.value)}>
                {choices.map((p) => (
                    <option key={p.code} value={p.code}>
                        {p.name}: {p.maxShops === null ? 'no shop limit' : `${p.maxShops} ${p.maxShops === 1 ? 'shop' : 'shops'}`}
                        {p.monthlyPriceMinor !== null ? `, ${formatKsh(p.monthlyPriceMinor)} a month` : ''}
                        {p.active ? '' : ' (retired)'}
                    </option>
                ))}
            </SelectField>
            <p className="text-sm text-ink-soft">They have {shopUse(summary.shopCount, summary.maxShops)} today.</p>
            {tooSmall && (
                <Alert>
                    They have {summary.shopCount} shops and the {titleCase(code)} plan allows {chosen.maxShops}. They must close
                    shops first.
                </Alert>
            )}
            <Actions busy={busy} label="Change plan" onCancel={onCancel} />
        </form>
    )
}

const SWITCH_OFF = [
    { value: 'suspend', label: 'Suspend' },
    { value: 'cancel', label: 'Cancel' },
]

export function SwitchOffForm({ client, busy, run, onCancel }) {
    const summary = client.summary
    const [kind, setKind] = useState('suspend')
    const [reason, setReason] = useState('')
    const [error, setError] = useState('')

    function submit(event) {
        event.preventDefault()
        setError('')
        if (!reason.trim()) return setError('Write why, for the history.')
        run(() => api.post(`/platform/clients/${summary.businessId}/${kind}`, { reason: reason.trim() }),
            kind === 'suspend' ? `${summary.name} is suspended.` : `${summary.name} is cancelled.`)
    }

    return (
        <form onSubmit={submit} className="space-y-5 rounded-2xl border border-ledger/20 bg-ledger-50 p-4 sm:p-5">
            <h3 className="font-semibold">Switch off {summary.name}</h3>
            <Segmented label="How" options={SWITCH_OFF} value={kind} onChange={setKind} />
            <p className="text-sm text-ink-soft">
                {kind === 'suspend'
                    ? 'For a pause, or unpaid time you are chasing. '
                    : 'For a client who has left. '}
                Everyone in {summary.name} is stopped at once: they can sign in only to see why. Nothing is deleted, and you
                can switch them back on at any time.
            </p>
            <Field id="off-reason" label="Why" maxLength={200} value={reason} onChange={(e) => setReason(e.target.value)} />
            {error && <Alert>{error}</Alert>}
            <Actions busy={busy} variant="danger" label={kind === 'suspend' ? 'Yes, suspend' : 'Yes, cancel'} onCancel={onCancel} />
        </form>
    )
}
