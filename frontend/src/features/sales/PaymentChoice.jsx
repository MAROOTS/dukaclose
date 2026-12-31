import { Banknote, NotebookPen, Smartphone, Store } from 'lucide-react'
import { SPLIT } from '../../hooks/usePayment'
import { formatKsh } from '../../lib/money'
import { methodLabel } from '../../lib/sales'
import Field from '../../ui/Field'

const ICONS = { CASH: Banknote, POCHI: Smartphone, TILL: Store, DENI: NotebookPen }

const linkButton = 'rounded-lg px-3 py-2 text-sm font-medium text-forest-700 hover:bg-forest-50 disabled:cursor-not-allowed disabled:text-ink-faint disabled:hover:bg-transparent'

/** One tap for the way it was paid. The boxes only appear for the rare payment that is split. */
export default function PaymentChoice({ methods, payment, hints = {}, label, idPrefix, boxLabel = (m) => m.label }) {
    const { choice, split, left, invalid } = payment

    if (split) {
        return (
            <div className="space-y-3">
                {methods.map((m) => (
                    <div key={m.value} className="flex items-end gap-2">
                        <div className="min-w-0 flex-1">
                            <Field id={`${idPrefix}-${m.value}`} label={boxLabel(m)} inputMode="decimal" placeholder="0"
                                   value={payment.boxes[m.value] ?? ''} onChange={(e) => payment.setBox(m.value, e.target.value)} />
                        </div>
                        <button type="button" onClick={() => payment.fillRest(m.value)} disabled={invalid || left <= 0}
                                aria-label={`Put the rest in ${methodLabel(m.value)}`} className={`h-12 shrink-0 ${linkButton}`}>
                            The rest
                        </button>
                    </div>
                ))}
                <p role="status" className={`text-sm font-medium ${payment.matches ? 'text-forest-700' : 'text-ledger'}`}>
                    {invalid ? 'Check the amounts. Use numbers like 500 or 500.50.'
                        : left > 0 ? `${formatKsh(left)} still to go.`
                            : left < 0 ? `${formatKsh(-left)} too much.` : 'That adds up.'}
                </p>
                <button type="button" onClick={() => payment.choose(methods[0].value)} className={`-ml-3 ${linkButton}`}>
                    It was all paid one way
                </button>
            </div>
        )
    }

    return (
        <div>
            <div role="radiogroup" aria-label={label} className={`grid grid-cols-2 gap-2 ${methods.length === 4 ? 'sm:grid-cols-4' : 'sm:grid-cols-3'}`}>
                {methods.map((m) => {
                    const Icon = ICONS[m.value]
                    const selected = m.value === choice
                    return (
                        <button key={m.value} type="button" role="radio" aria-checked={selected} onClick={() => payment.choose(m.value)}
                                className={`flex h-14 items-center gap-3 rounded-xl border px-4 font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600 ${
                                    selected ? 'border-forest-600 bg-forest-600 text-white' : 'border-line-strong bg-surface text-ink hover:bg-ink/5'
                                }`}>
                            <Icon className="h-5 w-5 shrink-0" aria-hidden="true" /> {methodLabel(m.value)}
                        </button>
                    )
                })}
            </div>
            {hints[choice] && <p className="mt-3 text-sm text-ink-soft">{hints[choice]}</p>}
            <button type="button" onClick={() => payment.choose(SPLIT)} className={`-ml-3 mt-1 ${linkButton}`}>
                Paid in more than one way?
            </button>
        </div>
    )
}
