/** Cents -> "KSh 1,200" or "KSh 1,200.50". Works for fractional cents too (average costs). */
export function formatKsh(minor) {
    if (minor === null || minor === undefined) return '—'
    const shillings = Math.round(Number(minor)) / 100
    const rounded = Math.round(shillings * 100) / 100
    const hasCents = !Number.isInteger(rounded)
    return (
        'KSh ' +
        rounded.toLocaleString('en-KE', {
            minimumFractionDigits: hasCents ? 2 : 0,
            maximumFractionDigits: 2,
        })
    )
}

/**
 * "190", "190.5", "1,200.50" -> cents (19000, 19050, 120050). Returns null when invalid.
 * Done with string handling, never floating point.
 */
export function parseKshToMinor(text, maxMinor = 1_000_000_000) {
    const cleaned = String(text).replace(/[,\s]/g, '')
    if (!/^\d+(\.\d{1,2})?$/.test(cleaned)) return null
    const [whole, fraction = ''] = cleaned.split('.')
    const minor = Number(whole) * 100 + Number(fraction.padEnd(2, '0'))
    return minor <= maxMinor ? minor : null
}

/** What was typed in the bargaining box: { minor } (null for a fixed price), or { error } saying what to fix. */
export function readLowestPrice(on, text, priceMinor) {
    if (!on) return { minor: null }
    if (priceMinor === null) return { error: 'Enter the selling price first, then the lowest price.' }
    const minor = parseKshToMinor(text)
    if (!minor) return { error: 'Enter the lowest price as a number, like 2500. Untick bargaining if the price is fixed.' }
    if (minor >= priceMinor) return { error: 'The lowest price must be below the selling price.' }
    return { minor }
}

/** Cents -> text for an input box: 19000 -> "190", 19050 -> "190.50" */
export function minorToInput(minor) {
    if (minor === null || minor === undefined) return ''
    const shillings = Number(minor) / 100
    return Number.isInteger(shillings) ? String(shillings) : shillings.toFixed(2)
}