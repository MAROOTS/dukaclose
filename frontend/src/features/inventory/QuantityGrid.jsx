import { variantLabel } from '../../lib/products'

/** One small number box for each size, under its colour. groups: [{ colour, rows: [{ key, size, colour, note }] }] */
export default function QuantityGrid({ groups, values, onChange }) {
    return (
        <div className="space-y-5">
            {groups.map(({ colour, rows }) => (
                <fieldset key={colour ?? ''}>
                    {colour && <legend className="mb-2 text-sm font-semibold">{colour}</legend>}
                    <div className="grid grid-cols-3 gap-2.5 sm:grid-cols-4">
                        {rows.map((row) => (
                            <label key={row.key} className="block rounded-xl border border-line-strong bg-surface p-2.5 focus-within:border-forest-600 focus-within:ring-4 focus-within:ring-forest-600/15">
                                <span className="flex items-baseline justify-between gap-1 text-sm">
                                    <span className="truncate font-medium">{row.size ?? 'Pieces'}</span>
                                    {row.note && <span className="shrink-0 text-xs tabular-nums text-ink-faint">{row.note}</span>}
                                </span>
                                <input
                                    aria-label={`How many: ${variantLabel(row)}`}
                                    inputMode="numeric"
                                    autoComplete="off"
                                    placeholder="0"
                                    value={values[row.key] ?? ''}
                                    onChange={(e) => onChange({ ...values, [row.key]: e.target.value })}
                                    className="mt-1 w-full bg-transparent text-xl tabular-nums placeholder:text-ink-faint/60 focus:outline-none"
                                />
                            </label>
                        ))}
                    </div>
                </fieldset>
            ))}
        </div>
    )
}
