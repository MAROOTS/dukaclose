import { useState } from 'react'
import api, { errorMessage } from '../../api/client'
import { useGet } from '../../hooks/useGet'
import { formatKsh, minorToInput, parseKshToMinor } from '../../lib/money'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import Spinner from '../../ui/Spinner'

function PlanCard({ plan, onSaved }) {
    const [name, setName] = useState(plan.name)
    const [maxShops, setMaxShops] = useState(plan.maxShops === null ? '' : String(plan.maxShops))
    const [price, setPrice] = useState(minorToInput(plan.monthlyPriceMinor))
    const [active, setActive] = useState(plan.active)
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState('')
    const [saved, setSaved] = useState(false)

    async function submit(event) {
        event.preventDefault()
        if (saving) return
        setError('')
        setSaved(false)
        if (!name.trim()) return setError('Give the plan a name.')
        const shops = maxShops.trim() === '' ? null : Number(maxShops)
        if (shops !== null && !(Number.isInteger(shops) && shops >= 1)) return setError('Shops must be a whole number, 1 or more, or empty for no limit.')
        const priceMinor = price.trim() === '' ? null : parseKshToMinor(price)
        if (price.trim() !== '' && priceMinor === null) return setError('Enter the price in shillings, like 1500.')

        setSaving(true)
        try {
            await api.put(`/platform/plans/${plan.code}`, { name: name.trim(), maxShops: shops, monthlyPriceMinor: priceMinor, active })
            setSaved(true)
            await onSaved()
        } catch (err) {
            setError(errorMessage(err, 'Could not save the plan. Nothing was changed.'))
        } finally {
            setSaving(false)
        }
    }

    return (
        <li className="rounded-2xl border border-line bg-surface p-4 sm:p-5">
            <div className="flex flex-wrap items-baseline justify-between gap-2">
                <h2 className="font-display text-2xl font-medium">{plan.name}</h2>
                <span className="text-sm text-ink-soft">
                    {plan.clients} {plan.clients === 1 ? 'client' : 'clients'}
                    {plan.monthlyPriceMinor !== null ? `, ${formatKsh(plan.monthlyPriceMinor)} a month` : ''}
                </span>
            </div>
            <form onSubmit={submit} className="mt-4 space-y-4">
                <Field id={`plan-name-${plan.code}`} label="Name" maxLength={60} value={name} onChange={(e) => { setName(e.target.value); setSaved(false) }} />
                <div className="grid gap-4 sm:grid-cols-2">
                    <Field id={`plan-shops-${plan.code}`} label="Shops allowed" type="number" inputMode="numeric" min={1}
                           value={maxShops} onChange={(e) => { setMaxShops(e.target.value); setSaved(false) }}
                           placeholder="No limit" hint="Empty means no limit." />
                    <Field id={`plan-price-${plan.code}`} label="Price a month (KSh)" inputMode="decimal"
                           value={price} onChange={(e) => { setPrice(e.target.value); setSaved(false) }}
                           placeholder="Not set" hint="Used to suggest the amount when you record a payment." />
                </div>
                <label className="flex cursor-pointer items-start gap-3 text-sm">
                    <input type="checkbox" checked={active} onChange={(e) => { setActive(e.target.checked); setSaved(false) }}
                           className="mt-0.5 h-4 w-4 shrink-0 rounded border-line-strong accent-forest-600" />
                    <span>
                        <span className="block font-medium">Offered</span>
                        <span className="block text-ink-soft">A plan no longer offered stays with the clients already on it.</span>
                    </span>
                </label>
                {error && <Alert>{error}</Alert>}
                {saved && <Notice>Saved.</Notice>}
                <Button type="submit" variant="quiet" className="border border-line-strong" loading={saving}>Save {plan.name}</Button>
            </form>
        </li>
    )
}

export default function PlansPage() {
    const { data, loading, error, reload } = useGet('/platform/plans')

    return (
        <div>
            <h1 className="font-display text-4xl font-medium tracking-tight">Plans</h1>
            <p className="mt-2 text-ink-soft">
                Plans differ only by how many shops a client may run. A limit cannot go below what a client on the plan
                already has.
            </p>
            {error && <div className="mt-6"><Alert>{error}</Alert></div>}
            {loading && !data && <Spinner />}
            {data && (
                <ul className="mt-8 space-y-4">
                    {data.map((plan) => <PlanCard key={plan.code} plan={plan} onSaved={reload} />)}
                </ul>
            )}
        </div>
    )
}
