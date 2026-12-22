import { Check } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useGet } from '../../hooks/useGet'
import { buttonClass } from '../../ui/Button'
import Spinner from '../../ui/Spinner'

const ADD_SHOP = {
    key: 'shop',
    title: 'Add your shop',
    text: 'Give it the name you and your cashiers call it.',
    actions: [{ to: '/shops', label: 'Add a shop' }],
}

const ADD_ITEMS = {
    key: 'items',
    title: 'Add what you sell',
    text: 'Import a spreadsheet, or type items in one by one. A few are enough to start.',
    actions: [
        { to: '/stock/import', label: 'Import items' },
        { to: '/stock/new', label: 'Add one item' },
    ],
}

const STOCK_ITEMS = {
    key: 'stock',
    title: 'Enter prices and stock',
    text: 'An item can be sold once it has a price and stock on the shelf. Tap an item to fill them in.',
    actions: [{ to: '/stock', label: 'Go to stock' }],
}

const ADD_CASHIER = {
    key: 'cashier',
    title: 'Add a cashier',
    text: 'They sign in with their own phone number. Skip this if you sell alone.',
    actions: [{ to: '/staff', label: 'Add a cashier' }],
    optional: true,
}

const OPEN_DAY = {
    key: 'day',
    title: 'Open your first day',
    text: 'Count the cash in the drawer, then open today’s book further down this page.',
    actions: [{ focus: 'opening-float', label: 'Open the day' }],
}

const STEPS = [ADD_SHOP, ADD_ITEMS, STOCK_ITEMS, ADD_CASHIER, OPEN_DAY]

// A sold-out item keeps its average cost (0 until stock first arrives), so selling the last one does not undo the step
const sellable = (row) => row.priceMinor !== null && (Number(row.onHand) > 0 || Number(row.averageCostMinor) > 0)

function Action({ action, primary }) {
    const className = primary ? buttonClass() : `${buttonClass('quiet')} border border-line-strong`
    if (action.to) return <Link to={action.to} className={className}>{action.label}</Link>
    return (
        <button type="button" className={className} onClick={() => document.getElementById(action.focus)?.focus()}>
            {action.label}
        </button>
    )
}

function Step({ step, number, done, current, available }) {
    return (
        <li className="flex gap-4 py-5" aria-current={current ? 'step' : undefined}>
            <span
                aria-hidden="true"
                className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-sm font-semibold tabular-nums ${
                    done ? 'bg-forest-600 text-white' : current ? 'bg-forest-100 text-forest-800' : 'border border-line-strong text-ink-soft'
                }`}
            >
                {done ? <Check className="h-4 w-4" /> : number}
            </span>
            <div className="min-w-0 flex-1 pt-1">
                <h3 className={`font-semibold ${done ? 'text-ink-soft' : 'text-ink'}`}>
                    {step.title}
                    {done && <span className="sr-only"> (done)</span>}
                    {step.optional && !done && <span className="ml-2 text-sm font-normal text-ink-soft">Optional</span>}
                </h3>
                {!done && <p className="mt-1 text-sm leading-6 text-ink-soft">{step.text}</p>}
                {!done && available && (
                    <div className="mt-3 flex flex-wrap gap-3">
                        {step.actions.map((action, i) => (
                            <Action key={action.label} action={action} primary={current && i === 0} />
                        ))}
                    </div>
                )}
            </div>
        </li>
    )
}

function Card({ children }) {
    return (
        <section aria-labelledby="setup-title" className="mt-8 rounded-2xl border border-line bg-surface p-5 sm:p-8">
            <h2 id="setup-title" className="font-display text-2xl font-medium">Get your shop ready</h2>
            {children}
        </section>
    )
}

function Checklist({ done }) {
    const required = STEPS.filter((s) => !s.optional)
    const left = required.filter((s) => !done[s.key]).length
    const current = required.find((s) => !done[s.key])
    return (
        <Card>
            <p className="mt-1 text-ink-soft">{left === 1 ? '1 step' : `${left} steps`} left before your first sale.</p>
            <ol className="mt-4 divide-y divide-line border-t border-line">
                {STEPS.map((step, i) => (
                    <Step
                        key={step.key}
                        step={step}
                        number={i + 1}
                        done={done[step.key]}
                        current={step === current}
                        // every other step needs a shop to work in, and stock needs an item
                        available={step.key === 'shop' || (done.shop && (step.key !== 'stock' || done.items))}
                    />
                ))}
            </ol>
        </Card>
    )
}

/** An owner with no shop at all: every step is still ahead. */
export function FirstShopChecklist() {
    return <Checklist done={{}} />
}

/**
 * What is left before this shop can sell, worked out from what is really in it, so nothing is stored.
 * Gone for good once the shop has closed a day, and then it asks the server for nothing.
 */
export default function SetupChecklist({ shop, status }) {
    const settingUp = Boolean(status) && status.lastCloseDate === null
    const inventory = useGet(settingUp ? `/shops/${shop.id}/inventory` : null)
    const cashiers = useGet(settingUp ? `/shops/${shop.id}/cashiers` : null)

    if (!settingUp || inventory.error || cashiers.error) return null // a guide, not a gate: the page works without it
    if (!inventory.data || !cashiers.data) return <Card><Spinner className="mt-4" /></Card>

    const done = {
        shop: true,
        items: inventory.data.length > 0,
        stock: inventory.data.some(sellable),
        cashier: cashiers.data.length > 0,
        day: Boolean(status.openDay),
    }
    if (done.items && done.stock && done.day) return null

    return <Checklist done={done} />
}
