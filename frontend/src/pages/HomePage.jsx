import { ArrowUpRight, Check, Wallet } from 'lucide-react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { firstName } from '../lib/names'
import { buttonClass } from '../ui/Button'
import DayPanel from '../features/day/DayPanel'
import SetupChecklist, { FirstShopChecklist } from '../features/setup/SetupChecklist'
import { useShopDay } from '../hooks/useShopDay'

// Display only. The server decides which business day a transaction belongs to.
const dateFormat = new Intl.DateTimeFormat('en-KE', {
    timeZone: 'Africa/Nairobi',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
})

export default function HomePage() {
    const { me, isOwner, isPlatformAdmin, selectedShop } = useAuth()

    // someone who only runs the platform has no shop to show here
    if (!selectedShop && isPlatformAdmin && !isOwner) return <Navigate to="/platform" replace />

    if (selectedShop) return <ShopHome key={selectedShop.id} />

    if (isOwner) {
        return (
            <div>
                <h1 className="font-display text-4xl font-medium tracking-tight sm:text-5xl">
                    Karibu, {firstName(me.user.displayName)}
                </h1>
                <FirstShopChecklist />
            </div>
        )
    }

    return (
        <div className="max-w-md">
            <h1 className="font-display text-4xl font-medium tracking-tight">No shop yet</h1>
            <p className="mt-3 text-ink-soft">You are not assigned to a shop yet. Ask the owner to add you.</p>
        </div>
    )
}

function ShopHome() {
    const { me, isOwner, shops, selectedShop, selectShop } = useAuth()
    const day = useShopDay(selectedShop.id)
    const businessName = (id) => me.businesses.find((b) => b.id === id)?.name

    return (
        <div>
            <p className="text-ink-soft">{dateFormat.format(new Date())}</p>
            <h1 className="mt-1 font-display text-4xl font-medium tracking-tight sm:text-5xl">
                Habari, {firstName(me.user.displayName)}
            </h1>
            <p className="mt-3 text-ink-soft">
                You are working in {selectedShop.name} as {selectedShop.role === 'OWNER' ? 'the owner' : 'a cashier'}.
            </p>

            {selectedShop.role === 'OWNER' && <SetupChecklist shop={selectedShop} status={day.status} />}

            <DayPanel shop={selectedShop} day={day} />

            {isOwner && (
                <div className="mt-6 flex flex-wrap gap-3">
                    <Link to="/owner" className={`${buttonClass('quiet')} border border-line-strong`}>Open the overview</Link>
                    <Link to="/staff" className={`${buttonClass('quiet')} border border-line-strong`}>Manage staff</Link>
                </div>
            )}

            {isOwner && (
                <Link
                    to="/money"
                    className="mt-6 flex items-center gap-4 rounded-2xl border border-line bg-surface p-4 transition-colors hover:border-forest-200 hover:bg-forest-50/50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-forest-600"
                >
                    <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-forest-100 text-forest-700">
                        <Wallet className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <span className="min-w-0 flex-1">
                        <span className="block font-semibold text-ink">Money</span>
                        <span className="mt-0.5 block text-sm text-ink-soft">Record expenses, and other cash in or out.</span>
                    </span>
                    <ArrowUpRight className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden="true" />
                </Link>
            )}

            {isOwner && shops.length > 0 && (
                <section className="mt-12">
                    <div className="flex items-baseline justify-between gap-4">
                        <h2 className="font-display text-2xl font-medium">Your shops</h2>
                        <Link to="/shops" className="text-sm font-medium text-forest-700 hover:underline">Manage shops</Link>
                    </div>
                    <ul className="mt-4 divide-y divide-line border-y border-line">
                        {shops.map((shop) => {
                            const active = shop.id === selectedShop.id
                            return (
                                <li key={shop.id}>
                                    <button
                                        type="button"
                                        onClick={() => selectShop(shop.id)}
                                        aria-pressed={active}
                                        className="flex w-full items-center justify-between gap-4 py-4 text-left transition-colors hover:bg-ink/[0.03] focus-visible:outline-2 focus-visible:outline-offset-[-2px] focus-visible:outline-forest-600"
                                    >
                    <span className="min-w-0">
                      <span className="block truncate font-medium">{shop.name}</span>
                      <span className="block truncate text-sm text-ink-soft">{businessName(shop.businessId)}</span>
                    </span>
                                        {active ? (
                                            <span className="flex shrink-0 items-center gap-1.5 text-sm font-medium text-forest-700">
                        <Check className="h-4 w-4" aria-hidden="true" /> Working here
                      </span>
                                        ) : (
                                            <span className="shrink-0 text-sm text-ink-faint">Switch to this shop</span>
                                        )}
                                    </button>
                                </li>
                            )
                        })}
                    </ul>
                </section>
            )}
        </div>
    )
}