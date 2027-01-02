import { compareSizes, variantLabel } from './products'
import { parseQty } from './units'

const range = (from, to) => Array.from({ length: to - from + 1 }, (_, i) => String(from + i))

export const SIZE_GROUPS = [
    { value: 'shoes', label: 'Shoes', sizes: range(36, 46) },
    { value: 'kids', label: 'Kids', sizes: range(22, 35) },
    { value: 'clothes', label: 'Clothes', sizes: ['XS', 'S', 'M', 'L', 'XL', 'XXL', '3XL'] },
    { value: 'waist', label: 'Trousers', sizes: range(28, 42).filter((n) => n % 2 === 0) },
]

export const COLOURS = ['Black', 'White', 'Brown', 'Grey', 'Blue', 'Red', 'Green', 'Pink', 'Beige']

export const MAX_VARIANTS = 100
export const EMPTY_CHOICE = { sizes: [], colours: [], moreSizes: '', moreColours: '' }

const tidy = (text) => text.trim().replace(/\s+/g, ' ')
const typed = (text) => text.split(',').map(tidy).filter(Boolean)
const unique = (list) => list.filter((x, i) => list.findIndex((y) => y.toLowerCase() === x.toLowerCase()) === i)

/** The chosen and the typed together: [{ key, size, colour }] for every size in every colour, or [] when nothing is chosen. */
export function combinations(choice) {
    const sizes = unique([...choice.sizes, ...typed(choice.moreSizes)]).sort(compareSizes)
    const colours = unique([...choice.colours, ...typed(choice.moreColours)])
    if (sizes.length === 0 && colours.length === 0) return []
    return (colours.length ? colours : [null]).flatMap((colour) =>
        (sizes.length ? sizes : [null]).map((size) => ({ key: variantLabel({ size, colour }).toLowerCase(), size, colour })))
}

/** What was typed in the grid: { counts: key -> number, total }, or { error }. An empty box is 0. */
export function readCounts(rows, values) {
    const counts = {}
    let total = 0
    for (const row of rows) {
        const text = (values[row.key] ?? '').trim()
        const quantity = text ? parseQty(text, 0, { allowZero: true }) : 0
        if (quantity === null) return { error: `Enter a whole number for ${variantLabel(row)}, or leave it empty.` }
        counts[row.key] = quantity
        total += quantity
    }
    return { counts, total }
}
