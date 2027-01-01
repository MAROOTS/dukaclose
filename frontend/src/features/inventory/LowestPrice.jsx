import Field from '../../ui/Field'

/** The bargaining choice on an item: a tick box, and the lowest price once it is ticked. */
export default function LowestPrice({ id, unitName, on, onToggle, value, onChange }) {
    return (
        <div>
            <label className="flex items-start gap-3 text-sm">
                <input type="checkbox" checked={on} onChange={(e) => onToggle(e.target.checked)}
                       className="mt-0.5 h-5 w-5 rounded border-line-strong accent-forest-600" />
                <span>
                    <span className="font-medium">Customers can bargain on this item</span>
                    <span className="block text-ink-soft">You choose how low the price can go.</span>
                </span>
            </label>
            {on && (
                <div className="mt-4">
                    <Field id={id} label={`Lowest price for one ${unitName} (KSh)`} inputMode="decimal" placeholder="e.g. 2500"
                           hint="Your cashiers can see this. They cannot sell for less."
                           value={value} onChange={(e) => onChange(e.target.value)} />
                </div>
            )}
        </div>
    )
}
