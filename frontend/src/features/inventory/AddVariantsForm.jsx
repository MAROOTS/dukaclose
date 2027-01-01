import { useMemo, useState } from 'react'
import api, { errorMessage } from '../../api/client'
import { parseKshToMinor } from '../../lib/money'
import { byColour, variantLabel } from '../../lib/products'
import { combinations, EMPTY_CHOICE, MAX_VARIANTS, readCounts } from '../../lib/variants'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import QuantityGrid from './QuantityGrid'
import VariantChooser from './VariantChooser'

/** More sizes or colours of a product that is already there. The ones it has are left out by themselves. */
export default function AddVariantsForm({ shopId, productId, rows, onDone }) {
    const [choice, setChoice] = useState(EMPTY_CHOICE)
    const [counts, setCounts] = useState({})
    const [cost, setCost] = useState('')
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState('')

    const fresh = useMemo(() => {
        const have = new Set(rows.map((r) => variantLabel(r).toLowerCase()))
        return combinations(choice).filter((c) => !have.has(c.key))
    }, [choice, rows])
    const chosen = combinations(choice).length
    const typed = readCounts(fresh, counts)
    const costEachMinor = parseKshToMinor(cost)
    const hasColours = rows.some((r) => r.colour)

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone('')
        if (chosen === 0) return setError('Choose the sizes or colours to add.')
        if (fresh.length === 0) return setError('You already have those. Choose a size or colour that is not in the list above.')
        if (fresh.length > MAX_VARIANTS) return setError(`Add up to ${MAX_VARIANTS} at a time.`)
        if (typed.error) return setError(typed.error)
        if (typed.total > 0 && costEachMinor === null) return setError('Enter what one cost you. Use 0 if it was free.')

        setSubmitting(true)
        try {
            await api.post(`/shops/${shopId}/products/${productId}/variants`, {
                costEachMinor: typed.total > 0 ? costEachMinor : null,
                variants: fresh.map((c) => ({ size: c.size, colour: c.colour, quantity: typed.counts[c.key] })),
            })
            setDone(`Added ${fresh.map(variantLabel).slice(0, 6).join('; ')}${fresh.length > 6 ? ` and ${fresh.length - 6} more` : ''}.`)
            setChoice(EMPTY_CHOICE)
            setCounts({})
            setCost('')
            await onDone()
        } catch (err) {
            setError(errorMessage(err, 'Could not save. Nothing was added.'))
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-6">
            <p className="text-sm text-ink-soft">
                They take the price the others have.{hasColours && ' Choose the colour too, like size 43 in Black.'}
            </p>
            <VariantChooser choice={choice} onChange={setChoice} />
            {fresh.length > 0 && fresh.length <= MAX_VARIANTS && (
                <div>
                    <h2 className="text-sm font-medium">How many of each do you have now?</h2>
                    <p className="mb-3 mt-1 text-sm text-ink-soft">
                        Leave a box empty if you have none.{chosen > fresh.length && ' The ones you already had are left out.'}
                    </p>
                    <QuantityGrid groups={byColour(fresh)} values={counts} onChange={setCounts} />
                </div>
            )}
            {typed.total > 0 && (
                <Field id="variants-cost" label="What one cost you (KSh)" inputMode="decimal" placeholder="e.g. 1800"
                       value={cost} onChange={(e) => setCost(e.target.value)} />
            )}
            {error && <Alert>{error}</Alert>}
            {done && <Notice>{done}</Notice>}
            <Button type="submit" loading={submitting}>Add them</Button>
        </form>
    )
}
