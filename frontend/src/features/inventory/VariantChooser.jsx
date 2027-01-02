import { useState } from 'react'
import { COLOURS, SIZE_GROUPS } from '../../lib/variants'
import Field from '../../ui/Field'
import Segmented from '../../ui/Segmented'

function Chips({ label, options, chosen, onChange }) {
    return (
        <div role="group" aria-label={label} className="flex flex-wrap gap-2">
            {options.map((option) => {
                const on = chosen.includes(option)
                return (
                    <button key={option} type="button" aria-pressed={on}
                            onClick={() => onChange(on ? chosen.filter((x) => x !== option) : [...chosen, option])}
                            className={`h-11 min-w-12 rounded-xl border px-3.5 text-sm font-medium tabular-nums transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600 ${
                                on ? 'border-forest-600 bg-forest-600 text-white' : 'border-line-strong bg-surface text-ink hover:border-ink-faint'
                            }`}>
                        {option}
                    </button>
                )
            })}
        </div>
    )
}

/** Tap the sizes and the colours you have. Anything not in the lists can be typed. */
export default function VariantChooser({ choice, onChange }) {
    const [group, setGroup] = useState('shoes')
    const set = (key) => (value) => onChange({ ...choice, [key]: value })
    const listed = SIZE_GROUPS.find((g) => g.value === group).sizes
    // a size picked under another heading stays in view, so nothing is chosen out of sight
    const sizes = [...listed, ...choice.sizes.filter((s) => !listed.includes(s))]

    return (
        <div className="space-y-6">
            <div>
                <h2 className="mb-1.5 text-sm font-medium">Which sizes do you have?</h2>
                <div className="space-y-3">
                    <Segmented label="Kind of sizes" value={group} onChange={setGroup} options={SIZE_GROUPS} />
                    <Chips label="Sizes" options={sizes} chosen={choice.sizes} onChange={set('sizes')} />
                    <Field id="more-sizes" label="Other sizes, with commas between" placeholder="e.g. 47, 48 or 50 ml, 100 ml"
                           value={choice.moreSizes} onChange={(e) => set('moreSizes')(e.target.value)} />
                </div>
            </div>
            <div>
                <h2 className="mb-1.5 text-sm font-medium">Which colours? Skip this if there is only one</h2>
                <div className="space-y-3">
                    <Chips label="Colours" options={COLOURS} chosen={choice.colours} onChange={set('colours')} />
                    <Field id="more-colours" label="Other colours, with commas between" placeholder="e.g. Maroon, Black and white"
                           value={choice.moreColours} onChange={(e) => set('moreColours')(e.target.value)} />
                </div>
            </div>
        </div>
    )
}
