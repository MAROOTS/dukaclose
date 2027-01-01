import { formatKsh } from './money'

/** Every word typed must be somewhere in the name, in any order: "air 42" finds "Nike Air, 42, Black". */
export function matches(name, query) {
    const text = name.toLowerCase()
    return query.toLowerCase().split(/[\s,]+/).every((word) => text.includes(word))
}

const LETTER_SIZES = ['XXS', 'XS', 'S', 'M', 'L', 'XL', 'XXL', '2XL', 'XXXL', '3XL', '4XL', '5XL']

/** 9 before 10, and S before M before L. Anything else goes by the alphabet, after those. */
export function compareSizes(a, b) {
    const order = [a, b].map((size) => {
        const letter = LETTER_SIZES.indexOf((size ?? '').toUpperCase())
        if (letter >= 0) return [1, letter]
        const number = parseFloat(size)
        return Number.isNaN(number) ? [2, 0] : [0, number]
    })
    return order[0][0] - order[1][0] || order[0][1] - order[1][1] || (a ?? '').localeCompare(b ?? '')
}

/** "42, Black", or whichever of the two it has. */
export const variantLabel = (row) => [row.size, row.colour].filter(Boolean).join(', ')

/** The sizes of one product under each colour: [{ colour, rows }]. */
export function byColour(rows) {
    const groups = new Map() // "black" and "Black" are one colour
    for (const row of rows) {
        const key = (row.colour ?? '').toLowerCase()
        if (!groups.has(key)) groups.set(key, { colour: row.colour, rows: [] })
        groups.get(key).rows.push(row)
    }
    return [...groups].sort(([a], [b]) => a.localeCompare(b))
        .map(([, { colour, rows: list }]) => ({ colour, rows: list.sort((a, b) => compareSizes(a.size, b.size)) }))
}

/** What a list shows: an ordinary item as itself, and a product once with all its sizes. Order is kept. */
export function groupRows(rows) {
    const products = new Map()
    const entries = []
    for (const row of rows) {
        const product = row.productId && products.get(row.productId)
        if (product) {
            product.rows.push(row)
        } else {
            const entry = { id: row.productId ?? row.itemId, name: row.productName ?? row.name, isProduct: Boolean(row.productId), rows: [row] }
            entries.push(entry)
            if (entry.isProduct) products.set(row.productId, entry)
        }
    }
    return entries
}

export const totalOnHand = (rows) => rows.reduce((sum, row) => sum + Number(row.onHand), 0)

/** "KSh 3,000", or "KSh 2,500 to KSh 3,000" when sizes differ, or null when none has a price. */
export function priceText(rows) {
    const prices = rows.map((r) => r.priceMinor).filter((p) => p !== null)
    if (prices.length === 0) return null
    const low = Math.min(...prices)
    const high = Math.max(...prices)
    return low === high ? formatKsh(low) : `${formatKsh(low)} to ${formatKsh(high)}`
}

/** "3 sizes", "3 colours" or "6 sizes and colours". */
export function variantCount(rows) {
    const n = rows.length
    const word = rows.every((r) => !r.colour) ? 'size' : rows.every((r) => !r.size) ? 'colour' : null
    return word ? `${n} ${word}${n === 1 ? '' : 's'}` : n === 1 ? '1 size' : `${n} sizes and colours`
}
