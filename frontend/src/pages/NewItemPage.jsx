import { useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { ChevronRight } from 'lucide-react'
import api, { errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import LowestPrice from '../features/inventory/LowestPrice'
import { formatKsh, parseKshToMinor, readLowestPrice } from '../lib/money'
import { UNITS, formatQty, parseQty } from '../lib/units'
import Alert from '../ui/Alert'
import BackLink from '../ui/BackLink'
import Button from '../ui/Button'
import Field from '../ui/Field'
import Notice from '../ui/Notice'
import Segmented from '../ui/Segmented'

const EMPTY = { name: '', packName: '', packSize: '', price: '', lowest: '', quantity: '', cost: '' }
const MAX_COST_MINOR = 10_000_000_000

/** What was typed, as the server wants it, or { error } saying what to fix. */
function read(form, unit, hasPack, bargain) {
    const u = UNITS[unit]
    const priceMinor = form.price.trim() ? parseKshToMinor(form.price) : null
    if (form.price.trim() && priceMinor === null) return { error: 'Enter the selling price as a number, like 190 or 190.50.' }
    const lowest = readLowestPrice(bargain, form.lowest, priceMinor)
    if (lowest.error) return { error: lowest.error }
    const lowestMinor = lowest.minor

    const packSize = hasPack ? parseQty(form.packSize, u.decimals) : null
    if (hasPack && (!form.packName.trim() || packSize === null)) return { error: 'Give the pack a name and a size, like Sack and 50.' }

    if (!form.quantity.trim()) {
        return form.cost.trim() ? { error: 'Enter how much you have now, or leave the buying price empty too.' }
            : { priceMinor, lowestMinor, packSize, stock: null }
    }
    const quantity = parseQty(form.quantity, u.decimals)
    if (quantity === null) return { error: `Enter how much you have now${u.decimals === 0 ? ' as a whole number' : ', like 12.5'}.` }
    const costMinor = parseKshToMinor(form.cost)
    if (costMinor === null) return { error: 'Enter what you buy it for. It is how your profit is worked out, and a good guess is fine.' }
    const totalCostMinor = Math.round((quantity / (packSize ?? 1)) * costMinor)
    if (totalCostMinor > MAX_COST_MINOR) return { error: 'That is too much stock value. Check the numbers.' }
    return { priceMinor, lowestMinor, packSize, stock: { quantity, totalCostMinor } }
}

/** Everything one item needs before it can be sold, on one page. Stays open for the next one. */
export default function NewItemPage() {
    const { me, selectedShop, shops } = useAuth()
    const [form, setForm] = useState(EMPTY)
    const [unit, setUnit] = useState('PIECE')
    const [hasPack, setHasPack] = useState(false)
    const [bargain, setBargain] = useState(false)
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState(null) // { id, text }
    // An item that was saved while its stock was not: only the stock is sent again, with the same request id
    const [unfinished, setUnfinished] = useState(null)

    if (!selectedShop || selectedShop.role !== 'OWNER') return <Navigate to="/stock" replace />

    const businessId = selectedShop.businessId
    const businessName = me.businesses.find((b) => b.id === businessId)?.name
    const severalShops = shops.filter((s) => s.businessId === businessId).length > 1
    const u = UNITS[unit]
    const pack = form.packName.trim().toLowerCase() || 'pack'
    const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))
    const { stock } = read(form, unit, hasPack, false)

    function finish(id, name, priceMinor, saved) {
        const have = saved ? `${formatQty(saved.quantity, unit)} in stock` : 'no stock yet'
        setDone({
            id,
            ready: Boolean(saved) && priceMinor !== null,
            text: priceMinor === null
                ? `${name} is added, with ${have}. It needs a selling price before you can sell it.`
                : saved ? `${name} is ready to sell: ${have}, at ${formatKsh(priceMinor)}.`
                    : `${name} is added at ${formatKsh(priceMinor)}, with no stock yet.`,
        })
        setUnfinished(null)
        setForm(EMPTY)
        setHasPack(false)
        setBargain(false)
        document.getElementById('item-name')?.focus()
    }

    async function saveStock(item) {
        try {
            await api.post(`/shops/${selectedShop.id}/inventory/${item.id}/opening`, {
                requestId: item.requestId, quantity: item.stock.quantity, packs: null,
                totalCostMinor: item.stock.totalCostMinor, note: null,
            })
            finish(item.id, item.name, item.priceMinor, item.stock)
        } catch (err) {
            setUnfinished(item)
            // no answer at all: the usual words would say nothing was saved, but the item was
            setError(err.response ? errorMessage(err, 'The stock was not saved.') : 'Cannot reach the server. Check your internet connection, then save the stock again.')
        }
    }

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone(null)
        const name = form.name.trim()
        const typed = read(form, unit, hasPack, bargain)
        if (typed.error) {
            setError(typed.error)
            return
        }

        setSubmitting(true)
        try {
            const { data } = await api.post(`/businesses/${businessId}/items`, {
                name,
                unit,
                packName: hasPack ? form.packName : null,
                packSize: typed.packSize,
                initialPriceMinor: typed.priceMinor,
                lowestPriceMinor: typed.lowestMinor,
            })
            if (typed.stock) {
                await saveStock({ id: data.id, name, priceMinor: typed.priceMinor, stock: typed.stock, requestId: crypto.randomUUID() })
            } else {
                finish(data.id, name, typed.priceMinor, null)
            }
        } catch (err) {
            setError(errorMessage(err, 'Could not add the item.'))
        } finally {
            setSubmitting(false)
        }
    }

    async function retryStock() {
        setError('')
        setSubmitting(true)
        await saveStock(unfinished)
        setSubmitting(false)
    }

    if (unfinished) {
        return (
            <div className="max-w-md">
                <BackLink to="/stock">Stock</BackLink>
                <h1 className="mt-4 font-display text-4xl font-medium tracking-tight">Almost done</h1>
                <p className="mt-3 text-ink-soft">
                    {unfinished.name} is added, but its stock of {formatQty(unfinished.stock.quantity, unit)} is not saved yet.
                </p>
                {error && <div className="mt-6"><Alert>{error}</Alert></div>}
                <div className="mt-6 flex flex-wrap items-center gap-3">
                    <Button onClick={retryStock} loading={submitting}>Save the stock again</Button>
                    <Link to={`/stock/${unfinished.id}`} className="rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50">
                        Open the item instead
                    </Link>
                </div>
            </div>
        )
    }

    return (
        <div>
            <BackLink to="/stock">Stock</BackLink>
            <h1 className="mt-4 font-display text-4xl font-medium tracking-tight">Add an item</h1>
            {severalShops && (
                <p className="mt-2 text-ink-soft">
                    The item and its price go to every shop of {businessName}. The stock goes to {selectedShop.name} only.
                </p>
            )}

            <Link to="/stock/new/sizes" className="mt-6 flex max-w-md items-center justify-between gap-4 rounded-xl border border-line-strong bg-surface px-4 py-3.5 transition-colors hover:border-forest-600 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600">
                <span>
                    <span className="block font-medium">Shoes or clothes?</span>
                    <span className="block text-sm text-ink-soft">Add all the sizes and colours at once.</span>
                </span>
                <ChevronRight className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden="true" />
            </Link>

            {done && (
                <div className="mt-6 max-w-md">
                    <Notice>{done.text} Add the next one below.</Notice>
                    <div className="mt-2 flex flex-wrap gap-1">
                        <Link to={done.ready ? '/sell' : `/stock/${done.id}`} className="rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50">
                            {done.ready ? 'Start selling' : 'Finish this item'}
                        </Link>
                        <Link to="/stock" className="rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50">See all items</Link>
                    </div>
                </div>
            )}

            <form onSubmit={handleSubmit} className="mt-8 max-w-md space-y-6">
                <Field id="item-name" label="Item name" required maxLength={120} placeholder="e.g. Sugar"
                       value={form.name} onChange={set('name')} />

                <div>
                    <span className="mb-1.5 block text-sm font-medium">How do you sell it?</span>
                    <Segmented label="Unit" value={unit} onChange={setUnit}
                               options={Object.entries(UNITS).map(([value, { label }]) => ({ value, label }))} />
                </div>

                <Field id="item-price" label={`Selling price for one ${u.one} (KSh)`} inputMode="decimal" placeholder="e.g. 190"
                       value={form.price} onChange={set('price')} />

                <LowestPrice id="item-lowest" unitName={u.one} on={bargain} onToggle={setBargain}
                             value={form.lowest} onChange={(lowest) => setForm((f) => ({ ...f, lowest }))} />

                <div>
                    <label className="flex items-start gap-3 text-sm">
                        <input type="checkbox" checked={hasPack} onChange={(e) => setHasPack(e.target.checked)}
                               className="mt-0.5 h-5 w-5 rounded border-line-strong accent-forest-600" />
                        <span>
                            <span className="font-medium">I buy it in sacks, cartons or crates</span>
                            <span className="block text-ink-soft">Then you can record deliveries by the sack.</span>
                        </span>
                    </label>

                    {hasPack && (
                        <div className="mt-4 space-y-4">
                            <Field id="pack-name" label="What do you call it?" maxLength={40} placeholder="e.g. Sack"
                                   value={form.packName} onChange={set('packName')} />
                            <Field id="pack-size" label={`How many ${u.plural} in one ${pack}?`} inputMode="decimal" placeholder="e.g. 50"
                                   value={form.packSize} onChange={set('packSize')} />
                        </div>
                    )}
                </div>

                <Field id="item-quantity" label={`How many ${u.plural} do you have now?`} inputMode="decimal" placeholder="e.g. 24"
                       hint="Count what is on the shelf. Leave it empty if you have none yet."
                       value={form.quantity} onChange={set('quantity')} />

                {form.quantity.trim() !== '' && (
                    <Field id="item-cost" label={`What you buy one ${hasPack ? pack : u.one} for (KSh)`} inputMode="decimal" placeholder="e.g. 150"
                           hint={stock ? `Your stock cost you ${formatKsh(stock.totalCostMinor)}.` : 'Only you can see this. It is how your profit is worked out.'}
                           value={form.cost} onChange={set('cost')} />
                )}

                {error && <Alert>{error}</Alert>}

                <Button type="submit" loading={submitting}>Save item</Button>
            </form>
        </div>
    )
}
