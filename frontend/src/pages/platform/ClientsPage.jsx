import { useState } from 'react'
import { Link } from 'react-router-dom'
import { BellRing, Building2, Clock, Plus, Search, Wallet } from 'lucide-react'
import StateBadge from '../../features/platform/StateBadge'
import { useGet } from '../../hooks/useGet'
import { shopUse, standing } from '../../lib/platform'
import { formatPhone } from '../../lib/phone'
import Alert from '../../ui/Alert'
import { buttonClass } from '../../ui/Button'
import Field from '../../ui/Field'
import Spinner from '../../ui/Spinner'

const FILTERS = [
    { value: 'ALL', label: 'All', test: () => true },
    { value: 'PENDING', label: 'Waiting', test: (c) => c.state === 'PENDING' },
    { value: 'TRIAL', label: 'Trial', test: (c) => c.state === 'TRIAL' },
    { value: 'ACTIVE', label: 'Paying', test: (c) => c.state === 'ACTIVE' },
    { value: 'LATE', label: 'Grace or read-only', test: (c) => c.state === 'GRACE' || c.state === 'READ_ONLY' },
    { value: 'OFF', label: 'Switched off', test: (c) => c.state === 'SUSPENDED' || c.state === 'CANCELLED' },
]

function Tile({ icon: Icon, value, label, detail, alert = false }) {
    return (
        <div className={`flex min-w-0 items-center gap-3 rounded-2xl border p-4 shadow-sm ${
            alert ? 'border-brass-500/40 bg-brass-500/10' : 'border-line bg-surface'
        }`}>
            <span className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${
                alert ? 'bg-brass-500/20 text-ink' : 'bg-forest-50 text-forest-700'
            }`}>
                <Icon className="h-5 w-5" aria-hidden="true" />
            </span>
            <div className="min-w-0">
                <p className="text-xl font-semibold tabular-nums text-ink">{value}</p>
                <p className="truncate text-xs font-medium text-ink-soft sm:text-sm">{label}</p>
                {detail && <p className="truncate text-xs text-ink-soft">{detail}</p>}
            </div>
        </div>
    )
}

const matches = (client, text) => {
    if (!text) return true
    const digits = text.replace(/\D/g, '')
    const haystack = `${client.name} ${client.ownerName ?? ''}`.toLowerCase()
    const phone = (client.ownerPhone ?? '').replace(/\D/g, '')
    // "0712..." and "+254712..." are the same number
    return haystack.includes(text.toLowerCase())
        || (digits.length >= 3 && (phone.includes(digits) || phone.includes(digits.replace(/^0/, '254'))))
}

export default function ClientsPage() {
    const { data, loading, error } = useGet('/platform/clients')
    const [filter, setFilter] = useState('ALL')
    const [search, setSearch] = useState('')

    const clients = data ?? []
    const count = (value) => clients.filter(FILTERS.find((f) => f.value === value).test).length
    const shown = clients.filter(FILTERS.find((f) => f.value === filter).test).filter((c) => matches(c, search.trim()))
    const waiting = count('PENDING')
    const late = count('LATE')
    const paying = clients.filter((c) => c.state === 'ACTIVE' && !c.billingExempt).length
    const neverBilled = clients.filter((c) => c.billingExempt).length
    const attention = [waiting && `${waiting} waiting`, late && `${late} behind on payment`].filter(Boolean).join(', ')

    return (
        <div>
            <div className="flex flex-wrap items-end justify-between gap-4">
                <div>
                    <h1 className="font-display text-4xl font-medium tracking-tight">Clients</h1>
                    <p className="mt-2 text-ink-soft">The businesses using Duka Close, and where each one stands.</p>
                </div>
                <Link to="/platform/clients/new" className={buttonClass()}>
                    <Plus className="h-4 w-4" aria-hidden="true" /> New client
                </Link>
            </div>

            {data && (
                <div className="mt-8 grid grid-cols-2 gap-3 sm:grid-cols-4">
                    <Tile icon={Building2} value={clients.length} label={clients.length === 1 ? 'Client' : 'Clients'}
                          detail={neverBilled ? `${neverBilled} never billed` : null} />
                    <Tile icon={Wallet} value={paying} label="Paying" />
                    <Tile icon={Clock} value={count('TRIAL')} label="On trial" />
                    <Tile icon={BellRing} value={waiting + late} label="Need you" detail={attention || null}
                          alert={waiting + late > 0} />
                </div>
            )}

            <div className="mt-8">
                <Field id="client-search" label="Find a client" icon={Search} placeholder="Business, owner or phone"
                       value={search} onChange={(e) => setSearch(e.target.value)} />
            </div>

            <div role="radiogroup" aria-label="Show" className="mt-4 flex flex-wrap gap-1.5">
                {FILTERS.map((f) => (
                    <button key={f.value} type="button" role="radio" aria-checked={filter === f.value}
                            onClick={() => setFilter(f.value)}
                            className={`h-10 rounded-full border px-4 text-sm font-medium transition-colors ${
                                filter === f.value ? 'border-forest-600 bg-forest-50 text-forest-800' : 'border-line-strong text-ink-soft hover:bg-ink/5'
                            }`}>
                        {f.label}{data ? ` (${count(f.value)})` : ''}
                    </button>
                ))}
            </div>

            {error && <div className="mt-6"><Alert>{error}</Alert></div>}
            {loading && !data && <Spinner />}

            {data && (
                shown.length === 0 ? (
                    <p className="mt-8 border-y border-line py-8 text-ink-soft">No clients here.</p>
                ) : (
                    <ul className="mt-8 divide-y divide-line border-y border-line">
                        {shown.map((c) => (
                            <li key={c.businessId}>
                                <Link to={`/platform/clients/${c.businessId}`}
                                      className="flex items-start justify-between gap-4 py-4 transition-colors hover:bg-ink/3 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-forest-600">
                                    <span className="min-w-0">
                                        <span className="block truncate font-medium">{c.name}</span>
                                        <span className="block truncate text-sm text-ink-soft">
                                            {c.ownerName ?? 'No owner'}{c.ownerPhone ? `, ${formatPhone(c.ownerPhone)}` : ''}
                                        </span>
                                        <span className="block text-sm text-ink-soft">{c.planName} plan, {shopUse(c.shopCount, c.maxShops)}</span>
                                    </span>
                                    <span className="flex max-w-[45%] shrink-0 flex-col items-end gap-1 text-right">
                                        <StateBadge state={c.state} billingExempt={c.billingExempt} />
                                        {standing(c) && <span className="text-sm text-ink-soft">{standing(c)}</span>}
                                    </span>
                                </Link>
                            </li>
                        ))}
                    </ul>
                )
            )}
        </div>
    )
}
