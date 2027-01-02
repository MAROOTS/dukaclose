import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import AddVariantsForm from '../features/inventory/AddVariantsForm'
import ProductDeliveryForm from '../features/inventory/ProductDeliveryForm'
import ProductPriceForm from '../features/inventory/ProductPriceForm'
import { useInventory } from '../hooks/useInventory'
import { byColour, priceText, totalOnHand, variantCount, variantLabel } from '../lib/products'
import { formatQty } from '../lib/units'
import BackLink from '../ui/BackLink'
import Segmented from '../ui/Segmented'
import Spinner from '../ui/Spinner'

/** One product and all its sizes and colours. Tap a size for its own price, corrections and history. */
export default function ProductPage() {
    const { productId } = useParams()
    const { selectedShop } = useAuth()
    const canManage = selectedShop?.role === 'OWNER'
    const { rows: all, loading, error, reload } = useInventory(selectedShop?.id)
    const [tab, setTab] = useState('receive')

    if (!selectedShop) return <p className="text-ink-soft">Choose a shop first.</p>
    if (loading) return <Spinner />
    const rows = all.filter((r) => r.productId === productId)
    if (rows.length === 0) {
        return (
            <div>
                <BackLink to="/stock">Stock</BackLink>
                <p className="mt-6 text-ink-soft">{error || 'This item was not found in the selected shop.'}</p>
            </div>
        )
    }

    const form = { shopId: selectedShop.id, productId, rows, onDone: reload }

    return (
        <div>
            <BackLink to="/stock">Stock</BackLink>
            <h1 className="mt-4 break-words font-display text-4xl font-medium tracking-tight">{rows[0].productName}</h1>
            <p className="mt-2 text-ink-soft">
                {priceText(rows) ?? 'No price set'}. {formatQty(totalOnHand(rows), 'PIECE')} left, in {variantCount(rows)}.
            </p>

            <section aria-label="Sizes and colours" className="mt-8 space-y-6 border-y border-line py-6">
                {byColour(rows).map(({ colour, rows: sizes }) => (
                    <div key={colour ?? ''}>
                        {colour && <h2 className="mb-2 text-sm font-semibold">{colour}</h2>}
                        <ul className="grid grid-cols-3 gap-2.5 sm:grid-cols-4 lg:grid-cols-6">
                            {sizes.map((r) => (
                                <li key={r.itemId}>
                                    <Link to={`/stock/${r.itemId}`} aria-label={`${variantLabel(r)}: ${Number(r.onHand)} left${r.lowStock ? ', low stock' : ''}`}
                                          className="block rounded-xl border border-line-strong bg-surface px-3 py-2.5 transition-colors hover:border-forest-600 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600">
                                        <span className="block truncate font-medium">{r.size ?? 'All'}</span>
                                        <span className={`block text-sm tabular-nums ${r.lowStock ? 'font-medium text-ledger' : 'text-ink-soft'}`}>
                                            {Number(r.onHand) > 0 ? `${Number(r.onHand)} left` : r.lowStock ? 'Sold out' : 'None'}
                                        </span>
                                    </Link>
                                </li>
                            ))}
                        </ul>
                    </div>
                ))}
                {canManage && <p className="text-sm text-ink-soft">Tap a size to correct its number, give it its own price or see its history.</p>}
            </section>

            {canManage && (
                <section className="mt-8 max-w-xl">
                    <Segmented label="Action" value={tab} onChange={setTab} options={[
                        { value: 'receive', label: 'Add stock' },
                        { value: 'price', label: 'Price' },
                        { value: 'sizes', label: 'Add sizes' },
                    ]} />
                    <div className="mt-6">
                        {tab === 'receive' && <ProductDeliveryForm {...form} />}
                        {tab === 'price' && <ProductPriceForm {...form} />}
                        {tab === 'sizes' && <AddVariantsForm {...form} />}
                    </div>
                </section>
            )}
        </div>
    )
}
