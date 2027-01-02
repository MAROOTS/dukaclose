import { useState } from 'react'
import api, { errorMessage } from '../../api/client'
import { formatKsh, parseKshToMinor } from '../../lib/money'
import { byColour } from '../../lib/products'
import { readCounts } from '../../lib/variants'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import QuantityGrid from './QuantityGrid'

/** A delivery of many sizes, saved together. */
export default function ProductDeliveryForm({ shopId, productId, rows, onDone }) {
    const [counts, setCounts] = useState({})
    const [cost, setCost] = useState('')
    // Reused on retries so a lost answer cannot count the delivery twice. New after a success.
    const [requestId, setRequestId] = useState(() => crypto.randomUUID())
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState('')

    const boxes = rows.map((r) => ({ key: r.itemId, size: r.size, colour: r.colour, note: `has ${Number(r.onHand)}` }))
    const typed = readCounts(boxes, counts)
    const costEachMinor = parseKshToMinor(cost)

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone('')
        if (typed.error) return setError(typed.error)
        if (typed.total === 0) return setError('Enter how many came for at least one size.')
        if (costEachMinor === null) return setError('Enter what one cost you. Use 0 if they were free.')

        setSubmitting(true)
        try {
            const lines = boxes.filter((b) => typed.counts[b.key] > 0).map((b) => ({ itemId: b.key, quantity: typed.counts[b.key] }))
            await api.post(`/shops/${shopId}/products/${productId}/deliveries`, { requestId, costEachMinor, lines })
            setDone(`${typed.total} added.`)
            setRequestId(crypto.randomUUID())
            setCounts({})
            setCost('')
            await onDone()
        } catch (err) {
            setError(err.response ? errorMessage(err, 'Could not save. Nothing was recorded.')
                : 'Cannot reach the server. Check your internet connection, then tap Save again. It will not be counted twice.')
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-5">
            <div>
                <h2 className="text-sm font-medium">How many came?</h2>
                <p className="mb-3 mt-1 text-sm text-ink-soft">Only the new ones. They are added to what you have.</p>
                <QuantityGrid groups={byColour(boxes)} values={counts} onChange={setCounts} />
            </div>
            <Field id="delivery-cost" label="What one cost you (KSh)" inputMode="decimal" placeholder="e.g. 1800"
                   hint={typed.total > 0 && costEachMinor !== null ? `${typed.total} in total, for ${formatKsh(typed.total * costEachMinor)}.` : 'The price of one, not of the whole delivery.'}
                   value={cost} onChange={(e) => setCost(e.target.value)} />
            {error && <Alert>{error}</Alert>}
            {done && <Notice>{done}</Notice>}
            <Button type="submit" loading={submitting}>Save delivery</Button>
        </form>
    )
}
