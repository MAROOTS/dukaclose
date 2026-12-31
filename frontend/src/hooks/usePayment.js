import { useState } from 'react'
import { minorToInput, parseKshToMinor } from '../lib/money'

export const SPLIT = 'SPLIT'

/**
 * How an amount is paid: all of it one way, which is almost always, or split over several.
 * total is in cents, or null while it is not known. One way always follows the total by itself.
 */
export function usePayment(methods, total) {
    const [choice, setChoice] = useState(methods[0].value)
    const [boxes, setBoxes] = useState({})
    const split = choice === SPLIT

    const amounts = {}
    let invalid = false
    for (const { value } of methods) {
        if (split) {
            const text = (boxes[value] ?? '').trim()
            const minor = text === '' ? 0 : parseKshToMinor(text)
            if (minor === null) invalid = true
            amounts[value] = minor ?? 0
        } else {
            amounts[value] = value === choice ? total ?? 0 : 0
        }
    }
    const paid = Object.values(amounts).reduce((a, b) => a + b, 0)
    const left = total === null ? 0 : total - paid

    return {
        choice, split, boxes, amounts, invalid, paid, left,
        matches: total !== null && !invalid && left === 0,
        choose(value) {
            if (value === SPLIT) setBoxes({})
            setChoice(value)
        },
        setBox: (method, text) => setBoxes((b) => ({ ...b, [method]: text })),
        /** Puts what is still missing into this box, on top of what it already holds. */
        fillRest: (method) => setBoxes((b) => ({ ...b, [method]: minorToInput(amounts[method] + left) })),
        reset() {
            setChoice(methods[0].value)
            setBoxes({})
        },
    }
}
