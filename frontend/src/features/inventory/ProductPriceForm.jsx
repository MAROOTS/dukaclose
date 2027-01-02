import { useState } from 'react'
import api, { errorMessage } from '../../api/client'
import { minorToInput, parseKshToMinor, readLowestPrice } from '../../lib/money'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import LowestPrice from './LowestPrice'

/** One price for every size and colour of a product in this shop. */
export default function ProductPriceForm({ shopId, productId, rows, onDone }) {
    const first = rows[0]
    const same = rows.every((r) => r.priceMinor === first.priceMinor && r.lowestPriceMinor === first.lowestPriceMinor)
    const [price, setPrice] = useState(same ? minorToInput(first.priceMinor) : '')
    const [bargain, setBargain] = useState(same && first.lowestPriceMinor !== null)
    const [lowest, setLowest] = useState(same ? minorToInput(first.lowestPriceMinor) : '')
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [done, setDone] = useState('')

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        setDone('')
        const priceMinor = parseKshToMinor(price)
        if (priceMinor === null) return setError('Enter the price as a number, like 3000.')
        const lowestPrice = readLowestPrice(bargain, lowest, priceMinor)
        if (lowestPrice.error) return setError(lowestPrice.error)

        setSubmitting(true)
        try {
            await api.put(`/shops/${shopId}/products/${productId}/price`, { priceMinor, lowestPriceMinor: lowestPrice.minor })
            setDone('Saved for every size and colour.')
            await onDone()
        } catch (err) {
            setError(errorMessage(err, 'Could not save. Nothing was changed.'))
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form onSubmit={handleSubmit} className="space-y-5">
            <Field id="product-price" label="Selling price for one (KSh)" inputMode="decimal"
                   hint={same ? 'For every size and colour, in this shop only.' : 'Your sizes have different prices now. This gives them all the same one, in this shop only.'}
                   value={price} onChange={(e) => setPrice(e.target.value)} />
            <LowestPrice id="product-lowest" unitName="piece" on={bargain} onToggle={setBargain} value={lowest} onChange={setLowest} />
            {error && <Alert>{error}</Alert>}
            {done && <Notice>{done}</Notice>}
            <Button type="submit" loading={submitting}>Save price</Button>
        </form>
    )
}
