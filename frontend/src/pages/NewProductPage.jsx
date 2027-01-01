import { useMemo, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import api, { errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import LowestPrice from '../features/inventory/LowestPrice'
import QuantityGrid from '../features/inventory/QuantityGrid'
import VariantChooser from '../features/inventory/VariantChooser'
import { formatKsh, parseKshToMinor, readLowestPrice } from '../lib/money'
import { byColour } from '../lib/products'
import { combinations, EMPTY_CHOICE, MAX_VARIANTS, readCounts } from '../lib/variants'
import Alert from '../ui/Alert'
import BackLink from '../ui/BackLink'
import Button from '../ui/Button'
import Field from '../ui/Field'
import Notice from '../ui/Notice'

const EMPTY = { name: '', price: '', lowest: '', cost: '' }

/** One shoe or one dress in all its sizes and colours, on one page. Stays open for the next one. */
export default function NewProductPage() {
    const { me, selectedShop, shops } = useAuth()
    const [form, setForm] = useState(EMPTY)
    const [choice, setChoice] = useState(EMPTY_CHOICE)
    const [counts, setCounts] = useState({})
    const [bargain, setBargain] = useState(false)
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState(null) // { id, text, ready }
    // Reused when the same form is sent again, so a lost answer cannot add it twice. New after a success.
    const [requestId, setRequestId] = useState(() => crypto.randomUUID())

    const rows = useMemo(() => combinations(choice), [choice])

    if (!selectedShop || selectedShop.role !== 'OWNER') return <Navigate to="/stock" replace />

    const businessId = selectedShop.businessId
    const businessName = me.businesses.find((b) => b.id === businessId)?.name
    const severalShops = shops.filter((s) => s.businessId === businessId).length > 1
    const tooMany = rows.length > MAX_VARIANTS
    const typed = readCounts(rows, counts)
    const costMinor = parseKshToMinor(form.cost)
    const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

    function problem() {
        if (rows.length === 0) return 'Choose at least one size or colour.'
        if (tooMany) return `That is ${rows.length} sizes and colours. Save up to ${MAX_VARIANTS} at a time, then add the rest.`
        if (typed.error) return typed.error
        if (typed.total > 0 && costMinor === null) return 'Enter what you buy one for. It is how your profit is worked out, and a good guess is fine.'
        return null
    }

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone(null)
        const priceMinor = form.price.trim() ? parseKshToMinor(form.price) : null
        if (form.price.trim() && priceMinor === null) return setError('Enter the selling price as a number, like 3000.')
        const lowest = readLowestPrice(bargain, form.lowest, priceMinor)
        const wrong = lowest.error ?? problem()
        if (wrong) return setError(wrong)

        setSubmitting(true)
        try {
            const { data } = await api.post(`/shops/${selectedShop.id}/products`, {
                requestId,
                name: form.name,
                priceMinor,
                lowestPriceMinor: lowest.minor,
                costEachMinor: typed.total > 0 ? costMinor : null,
                variants: rows.map((r) => ({ size: r.size, colour: r.colour, quantity: typed.counts[r.key] })),
            })
            const have = data.quantity > 0 ? `${data.quantity} in stock` : 'no stock yet'
            setDone({
                id: data.id,
                ready: data.quantity > 0 && priceMinor !== null,
                text: priceMinor === null
                    ? `${data.name} is added, with ${have}. It needs a selling price before you can sell it.`
                    : `${data.name} is added at ${formatKsh(priceMinor)}, with ${have}.`,
            })
            setRequestId(crypto.randomUUID())
            setForm(EMPTY)
            setCounts({})
            setBargain(false)
            window.scrollTo(0, 0)
        } catch (err) {
            // no answer: it may have been saved. The same id makes trying again safe.
            setError(err.response ? errorMessage(err, 'Could not add the item.')
                : 'Cannot reach the server. Check your internet connection, then tap Save again. It will not be added twice.')
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <div>
            <BackLink to="/stock/new">Add an item</BackLink>
            <h1 className="mt-4 font-display text-4xl font-medium tracking-tight">Add sizes and colours</h1>
            <p className="mt-2 max-w-xl text-ink-soft">
                For shoes, clothes and anything else that comes in sizes or colours. Each one keeps its own stock.
                {severalShops && ` The item and its price go to every shop of ${businessName}. The stock goes to ${selectedShop.name} only.`}
            </p>

            {done && (
                <div className="mt-6 max-w-xl">
                    <Notice>{done.text} Add the next one below. Your sizes and colours are still chosen.</Notice>
                    <div className="mt-2 flex flex-wrap gap-1">
                        <Link to={done.ready ? '/sell' : `/stock/product/${done.id}`} className="rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50">
                            {done.ready ? 'Start selling' : 'Finish this item'}
                        </Link>
                        <Link to="/stock" className="rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50">See all items</Link>
                    </div>
                </div>
            )}

            <form onSubmit={handleSubmit} className="mt-8 max-w-xl space-y-6">
                <Field id="product-name" label="Name, without the size" required maxLength={60} placeholder="e.g. Nike Air"
                       value={form.name} onChange={set('name')} />

                <VariantChooser choice={choice} onChange={setChoice} />

                <Field id="product-price" label="Selling price for one (KSh)" inputMode="decimal" placeholder="e.g. 3000"
                       hint="The same for every size. You can change one size later." value={form.price} onChange={set('price')} />

                <LowestPrice id="product-lowest" unitName="piece" on={bargain} onToggle={setBargain}
                             value={form.lowest} onChange={(lowest) => setForm((f) => ({ ...f, lowest }))} />

                {rows.length > 0 && !tooMany && (
                    <div>
                        <h2 className="text-sm font-medium">How many of each do you have now?</h2>
                        <p className="mb-3 mt-1 text-sm text-ink-soft">Leave a box empty if you have none.</p>
                        <QuantityGrid groups={byColour(rows)} values={counts} onChange={setCounts} />
                    </div>
                )}

                {(typed.total > 0 || typed.error) && (
                    <Field id="product-cost" label="What you buy one for (KSh)" inputMode="decimal" placeholder="e.g. 1800"
                           hint={costMinor !== null && typed.total > 0
                               ? `${typed.total} in total. Your stock cost you ${formatKsh(typed.total * costMinor)}.`
                               : 'Only you can see this. It is how your profit is worked out.'}
                           value={form.cost} onChange={set('cost')} />
                )}

                {tooMany && !error && <Alert>{problem()}</Alert>}
                {error && <Alert>{error}</Alert>}

                <Button type="submit" loading={submitting}>Save item</Button>
            </form>
        </div>
    )
}
