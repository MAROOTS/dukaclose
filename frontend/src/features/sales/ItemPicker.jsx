import { useMemo, useRef, useState } from 'react'
import { ChevronRight, Plus, Search } from 'lucide-react'
import { byColour, groupRows, matches, priceText, totalOnHand, variantLabel } from '../../lib/products'
import { formatKsh } from '../../lib/money'
import { UNITS, formatQty } from '../../lib/units'
import Sheet from '../../ui/Sheet'

const LIMIT = 30

function reasonNotSellable(row) {
    if (row.priceMinor === null) return 'No price yet. Ask the owner.'
    if (Number(row.onHand) <= 0) return 'Out of stock.'
    return null
}

/** A product is blocked only when every size is, and then for the reason of its first size. */
const reasonEntryBlocked = (entry) => (entry.rows.some((r) => !reasonNotSellable(r)) ? null : reasonNotSellable(entry.rows[0]))

/** The sizes and colours of one product. What is sold out is shown, so the cashier can say so. */
function SizeChoice({ entry, inCart, onPick }) {
    const onePrice = new Set(entry.rows.map((r) => r.priceMinor)).size === 1
    return (
        <div className="mt-2">
            <p className="text-ink-soft">{priceText(entry.rows)}</p>
            <div className="mt-5 space-y-5">
                {byColour(entry.rows).map(({ colour, rows }) => (
                    <div key={colour ?? ''}>
                        {colour && <h3 className="mb-2 text-sm font-semibold">{colour}</h3>}
                        <div className="grid grid-cols-3 gap-2.5 sm:grid-cols-4">
                            {rows.map((r) => {
                                const blocked = reasonNotSellable(r)
                                const qty = inCart[r.itemId]
                                return (
                                    <button key={r.itemId} type="button" disabled={Boolean(blocked)} onClick={() => onPick(r)} aria-label={variantLabel(r)}
                                            className="min-h-16 rounded-xl border border-line-strong px-2 py-2 text-center transition-colors hover:border-forest-600 hover:bg-forest-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600 disabled:cursor-not-allowed disabled:border-dashed disabled:bg-transparent disabled:text-ink-faint">
                                        <span className="block truncate text-lg font-semibold">{r.size ?? 'Choose'}</span>
                                        <span className="block text-xs tabular-nums text-ink-soft">
                                            {qty ? `${qty} in sale` : blocked ? (Number(r.onHand) <= 0 ? 'Sold out' : 'No price') : `${Number(r.onHand)} left`}
                                        </span>
                                        {!onePrice && !blocked && <span className="block text-xs tabular-nums">{formatKsh(r.priceMinor)}</span>}
                                    </button>
                                )
                            })}
                        </div>
                    </div>
                ))}
            </div>
        </div>
    )
}

export default function ItemPicker({ rows, inCart, onAdd }) {
    const [query, setQuery] = useState('')
    const [openId, setOpenId] = useState(null) // the product whose sizes are on screen
    const sheet = useRef(null)
    const needle = query.trim()

    const entries = useMemo(() => groupRows(rows), [rows])
    const found = useMemo(
        () =>
            needle
                // "air 42" finds the shoe, and its sizes open from there
                ? entries.filter((e) => e.rows.some((r) => matches(r.name, needle)))
                : entries.filter((e) => !reasonEntryBlocked(e)), // with no search, show only what can be sold
        [entries, needle],
    )
    const shown = found.slice(0, LIMIT)
    const open = entries.find((e) => e.id === openId)

    function handleAdd(row) {
        onAdd(row)
        setQuery('')
    }

    function handleTap(entry) {
        if (!entry.isProduct) return handleAdd(entry.rows[0])
        setOpenId(entry.id)
        sheet.current.showModal()
    }

    return (
        <div>
            <div className="relative">
                <label htmlFor="item-search" className="sr-only">Search items</label>
                <Search
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3.5 top-1/2 h-[18px] w-[18px] -translate-y-1/2 text-ink-faint"
                />
                <input
                    id="item-search"
                    type="search"
                    value={query}
                    onChange={(e) => setQuery(e.target.value)}
                    placeholder="Search items"
                    autoComplete="off"
                    className="h-12 w-full rounded-xl border border-line-strong bg-surface pl-11 pr-4 text-base text-ink placeholder:text-ink-faint focus:border-forest-600 focus:outline-none focus:ring-4 focus:ring-forest-600/15"
                />
            </div>

            {rows.length === 0 ? (
                <p className="mt-6 border-y border-line py-8 text-ink-soft">This shop has no items yet. The owner adds them in Stock.</p>
            ) : shown.length === 0 ? (
                <p className="mt-6 border-y border-line py-8 text-ink-soft">
                    {needle ? 'Nothing matches.' : 'Nothing is ready to sell. Items need a price and stock.'}
                </p>
            ) : (
                <ul className="mt-4 divide-y divide-line border-y border-line">
                    {shown.map((entry) => {
                        const blocked = reasonEntryBlocked(entry)
                        const { unit } = entry.rows[0]
                        const qty = entry.rows.reduce((sum, r) => sum + (Number(inCart[r.itemId]) || 0), 0)
                        const low = !entry.isProduct && entry.rows[0].lowStock
                        return (
                            <li key={entry.id}>
                                <button
                                    type="button"
                                    disabled={Boolean(blocked)}
                                    onClick={() => handleTap(entry)}
                                    aria-haspopup={entry.isProduct ? 'dialog' : undefined}
                                    className="flex w-full items-center justify-between gap-4 py-4 text-left transition-colors hover:bg-ink/[0.03] focus-visible:outline-2 focus-visible:outline-offset-[-2px] focus-visible:outline-forest-600 disabled:cursor-not-allowed disabled:opacity-55 disabled:hover:bg-transparent"
                                >
                                    <span className="min-w-0">
                                        <span className="block truncate font-medium">{entry.name}</span>
                                        <span className="block text-sm text-ink-soft">
                                            {blocked ?? (entry.isProduct ? priceText(entry.rows) : `${priceText(entry.rows)} per ${UNITS[unit].short}`)}
                                        </span>
                                    </span>
                                    <span className="flex shrink-0 items-center gap-3">
                                        {!blocked && (
                                            <span className={`text-sm tabular-nums ${low ? 'text-ledger' : 'text-ink-soft'}`}>
                                                {formatQty(totalOnHand(entry.rows), unit)} left
                                            </span>
                                        )}
                                        {qty > 0 && (
                                            <span className="rounded-full bg-forest-100 px-2.5 py-1 text-sm font-medium tabular-nums text-forest-800">
                                                {Number(qty.toFixed(3))} in sale
                                            </span>
                                        )}
                                        {!blocked && (entry.isProduct || !qty) && (
                                            <span className="flex h-9 w-9 items-center justify-center rounded-full border border-line-strong text-forest-700">
                                                {entry.isProduct ? <ChevronRight className="h-4 w-4" aria-hidden="true" /> : <Plus className="h-4 w-4" aria-hidden="true" />}
                                            </span>
                                        )}
                                    </span>
                                </button>
                            </li>
                        )
                    })}
                </ul>
            )}
            {found.length > LIMIT && (
                <p className="mt-3 text-sm text-ink-soft">Showing {LIMIT} of {found.length}. Type more to narrow it down.</p>
            )}

            <Sheet ref={sheet} title={open?.name ?? ''} onClose={() => setOpenId(null)}>
                {open && <SizeChoice entry={open} inCart={inCart} onPick={(row) => { handleAdd(row); sheet.current.close() }} />}
            </Sheet>
        </div>
    )
}
