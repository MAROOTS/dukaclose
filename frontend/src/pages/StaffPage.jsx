import { useState } from 'react'
import { Building2, KeyRound, Plus, UserCheck, Users, UserX, X } from 'lucide-react'
import api, { errorMessage } from '../api/client'
import { useAuth } from '../auth/AuthContext'
import { useGet } from '../hooks/useGet'
import { suggestPassword } from '../lib/password'
import { formatPhone, isValidPhone, normalisePhone } from '../lib/phone'
import Alert from '../ui/Alert'
import Button from '../ui/Button'
import Field, { SelectField } from '../ui/Field'
import Notice from '../ui/Notice'
import Spinner from '../ui/Spinner'

function PasswordField({ id, label, value, onChange }) {
    return (
        <Field id={id} label={label} value={value} onChange={(e) => onChange(e.target.value)} autoComplete="off"
               hint="Give this to them in person. They will choose their own at first sign-in."
               trailing={
                   <button type="button" onClick={() => onChange(suggestPassword())}
                           className="h-9 rounded-lg px-3 text-sm font-semibold text-forest-700 transition-colors hover:bg-forest-50">
                       Suggest
                   </button>
               } />
    )
}

function AddCashier({ businessId, shops, onDone }) {
    const [name, setName] = useState('')
    const [phone, setPhone] = useState('')
    const [password, setPassword] = useState(() => suggestPassword())
    const [picked, setPicked] = useState(() => new Set(shops.length === 1 ? [shops[0].id] : []))
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')
    const [handoff, setHandoff] = useState(null)

    function toggle(id) {
        setPicked((prev) => {
            const next = new Set(prev)
            if (next.has(id)) next.delete(id)
            else next.add(id)
            return next
        })
    }

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        if (!name.trim()) return setError('Enter their name.')
        if (!isValidPhone(phone)) return setError('Enter a Kenyan phone number, like 0712 345 678.')
        if (password.length < 8) return setError('The temporary password needs at least 8 characters.')
        if (picked.size === 0) return setError('Choose at least one shop.')

        setSubmitting(true)
        try {
            await api.post(`/businesses/${businessId}/cashiers`, {
                displayName: name.trim(), phone, password, shopIds: [...picked],
            })
            setHandoff({ name: name.trim(), phone: normalisePhone(phone), password })
            setName('')
            setPhone('')
            setPassword(suggestPassword())
            await onDone()
        } catch (err) {
            setError(errorMessage(err, 'Could not add the cashier. Nothing was saved.'))
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <div className="space-y-5">
            {handoff && (
                <div className="space-y-3">
                    <Notice>
                        {handoff.name} can sign in with {formatPhone(handoff.phone)} and the temporary password{' '}
                        <strong className="font-semibold tracking-wide">{handoff.password}</strong>. They will choose their own
                        password the first time.
                    </Notice>
                    <Button variant="quiet" onClick={() => setHandoff(null)} className="border border-line-strong">Done</Button>
                </div>
            )}
            <form onSubmit={handleSubmit} className="space-y-5">
                <Field id="staff-name" label="Name" maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />
                <Field id="staff-phone" label="Phone number" type="tel" inputMode="tel" placeholder="0712 345 678"
                       hint="They sign in with this number." value={phone} onChange={(e) => setPhone(e.target.value)} />
                <PasswordField id="staff-password" label="Temporary password" value={password} onChange={setPassword} />
                <fieldset>
                    <legend className="mb-2 text-sm font-semibold text-ink">Works in</legend>
                    <div className="grid gap-2">
                        {shops.map((s) => (
                            <label key={s.id} className={`flex min-w-0 cursor-pointer items-center gap-3 rounded-xl border p-3 text-sm transition-colors ${
                                picked.has(s.id) ? 'border-forest-100 bg-forest-50/70' : 'border-line bg-surface hover:border-line-strong'
                            }`}>
                                <input type="checkbox" checked={picked.has(s.id)} onChange={() => toggle(s.id)}
                                       className="h-4 w-4 shrink-0 rounded border-line-strong accent-forest-600" />
                                <span className="min-w-0 break-words font-medium">{s.name}</span>
                            </label>
                        ))}
                    </div>
                </fieldset>
                {error && <Alert>{error}</Alert>}
                <Button type="submit" loading={submitting}>
                    <Plus className="h-4 w-4" aria-hidden="true" /> Add cashier
                </Button>
            </form>
        </div>
    )
}

function StaffRow({ member, shops, businessId, onDone }) {
    const [mode, setMode] = useState(null) // null | 'reset' | 'deactivate'
    const [password, setPassword] = useState(() => suggestPassword())
    const [addShop, setAddShop] = useState('')
    const [busy, setBusy] = useState(false)
    const [error, setError] = useState('')
    const [notice, setNotice] = useState('')

    const activeShopIds = new Set(member.shops.filter((s) => s.active).map((s) => s.id))
    const available = shops.filter((s) => !activeShopIds.has(s.id))

    async function run(action, success) {
        if (busy) return
        setBusy(true)
        setError('')
        setNotice('')
        try {
            await action()
            setMode(null)
            if (success) setNotice(success)
            await onDone()
        } catch (err) {
            setError(errorMessage(err, 'Could not do that. Nothing was changed.'))
        } finally {
            setBusy(false)
        }
    }

    const base = `/businesses/${businessId}/cashiers/${member.userId}`

    return (
        <li className="rounded-2xl border border-line bg-surface p-4 shadow-sm transition-shadow hover:shadow-md sm:p-5">
            <div className="flex min-w-0 items-start gap-3">
                <span className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl text-sm font-bold ${
                    member.active ? 'bg-forest-100 text-forest-800' : 'bg-paper text-ink-soft'
                }`} aria-hidden="true">
                    {member.displayName.trim().slice(0, 1).toUpperCase() || 'S'}
                </span>
                <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                        <p className="min-w-0 break-words font-semibold text-ink">{member.displayName}</p>
                        <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                            member.active ? 'bg-forest-50 text-forest-800' : 'bg-ledger-50 text-ledger'
                        }`}>
                            {member.active ? 'Active' : 'Inactive'}
                        </span>
                    </div>
                    <p className="mt-0.5 text-sm text-ink-soft">{formatPhone(member.phone)}</p>
                    {member.active && member.mustChangePassword && (
                        <p className="mt-2 inline-flex items-center gap-1.5 text-xs font-medium text-ink-soft">
                            <KeyRound className="h-3.5 w-3.5" aria-hidden="true" /> Temporary password not changed
                        </p>
                    )}
                </div>
            </div>

            <div className="mt-5">
                <p className="mb-2 flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-ink-faint">
                    <Building2 className="h-3.5 w-3.5" aria-hidden="true" /> Shop access
                </p>
                <ul className="flex flex-wrap gap-2">
                    {member.shops.filter((s) => s.active).map((s) => (
                        <li key={s.id} className="flex max-w-full items-center gap-1 rounded-full border border-forest-100 bg-forest-50 py-1 pl-3 pr-1 text-sm text-forest-800">
                            <span className="min-w-0 break-words">{s.name}</span>
                            <button type="button" aria-label={`Remove from ${s.name}`} disabled={busy}
                                    onClick={() => run(() => api.delete(`/shops/${s.id}/cashiers/${member.userId}`))}
                                    className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full transition-colors hover:bg-forest-100 disabled:opacity-50">
                                <X className="h-3.5 w-3.5" aria-hidden="true" />
                            </button>
                        </li>
                    ))}
                    {activeShopIds.size === 0 && (
                        <li className="rounded-lg border border-dashed border-line-strong px-3 py-2 text-sm text-ink-soft">
                            Not assigned to any shop
                        </li>
                    )}
                </ul>
            </div>

            {available.length > 0 && (
                <div className="mt-4 flex min-w-0 items-end gap-2">
                    <div className="min-w-0 flex-1">
                        <SelectField id={`add-${member.userId}`} label="Add to a shop" value={addShop} onChange={(e) => setAddShop(e.target.value)}>
                            <option value="">Choose a shop</option>
                            {available.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
                        </SelectField>
                    </div>
                    <Button variant="quiet" disabled={!addShop || busy} className="shrink-0 border border-line-strong"
                            onClick={() => run(async () => { await api.post(`/shops/${addShop}/cashiers/${member.userId}`); setAddShop('') })}>
                        Add
                    </Button>
                </div>
            )}

            <div className="mt-5 flex flex-wrap gap-2 border-t border-line pt-4">
                <button type="button" disabled={busy} onClick={() => setMode(mode === 'reset' ? null : 'reset')}
                        className="inline-flex h-10 items-center gap-2 rounded-xl px-3 text-sm font-semibold text-forest-700 transition-colors hover:bg-forest-50 disabled:opacity-50">
                    <KeyRound className="h-4 w-4" aria-hidden="true" /> Reset password
                </button>
                {member.active ? (
                    <button type="button" disabled={busy} onClick={() => setMode(mode === 'deactivate' ? null : 'deactivate')}
                            className="inline-flex h-10 items-center gap-2 rounded-xl px-3 text-sm font-semibold text-ledger transition-colors hover:bg-ledger-50 disabled:opacity-50">
                        <UserX className="h-4 w-4" aria-hidden="true" /> Deactivate
                    </button>
                ) : (
                    <button type="button" disabled={busy} onClick={() => run(() => api.post(`${base}/activate`))}
                            className="inline-flex h-10 items-center gap-2 rounded-xl px-3 text-sm font-semibold text-forest-700 transition-colors hover:bg-forest-50 disabled:opacity-50">
                        <UserCheck className="h-4 w-4" aria-hidden="true" /> Reactivate
                    </button>
                )}
            </div>

            {mode === 'reset' && (
                <form className="mt-3 space-y-4 rounded-2xl border border-forest-100 bg-forest-50/40 p-4 sm:p-5"
                      onSubmit={(e) => {
                          e.preventDefault()
                          if (password.length < 8) return setError('The temporary password needs at least 8 characters.')
                          run(() => api.post(`${base}/reset-password`, { newPassword: password }),
                              `Their new temporary password is ${password}. They are signed out everywhere and must choose their own at the next sign-in.`)
                      }}>
                    <PasswordField id={`reset-${member.userId}`} label="New temporary password" value={password} onChange={setPassword} />
                    <div className="flex gap-3">
                        <Button type="submit" loading={busy}>Reset password</Button>
                        <Button type="button" variant="quiet" onClick={() => setMode(null)}>Cancel</Button>
                    </div>
                </form>
            )}

            {mode === 'deactivate' && (
                <div className="mt-3 space-y-4 rounded-2xl border border-ledger/20 bg-ledger-50 p-4 sm:p-5">
                    <p className="text-sm text-ink-soft">
                        {member.displayName} is signed out at once and cannot sign in. Everything they recorded stays in your books.
                        You can reactivate them later.
                    </p>
                    <div className="flex gap-3">
                        <Button variant="danger" loading={busy} onClick={() => run(() => api.post(`${base}/deactivate`))}>
                            Yes, deactivate
                        </Button>
                        <Button variant="quiet" onClick={() => setMode(null)}>Cancel</Button>
                    </div>
                </div>
            )}

            {error && <div className="mt-3"><Alert>{error}</Alert></div>}
            {notice && <div className="mt-3"><Notice>{notice}</Notice></div>}
        </li>
    )
}

export default function StaffPage() {
    const { me, selectedShop, shops } = useAuth()
    const businessId = selectedShop?.businessId ?? me.businesses[0]?.id
    const businessName = me.businesses.find((b) => b.id === businessId)?.name
    const businessShops = shops.filter((s) => s.businessId === businessId)
    const { data, loading, error, reload } = useGet(businessId ? `/businesses/${businessId}/cashiers` : null)

    const activeCount = data?.filter((member) => member.active).length ?? 0

    return (
        <div className="space-y-6">
            <header className="relative overflow-hidden rounded-3xl border border-forest-100 bg-gradient-to-br from-forest-50 via-surface to-surface p-5 sm:p-8">
                <div className="relative z-10 max-w-2xl">
                    <span className="inline-flex items-center gap-2 rounded-full border border-forest-100 bg-surface/80 px-3 py-1.5 text-xs font-semibold uppercase tracking-wide text-forest-800">
                        <Users className="h-3.5 w-3.5" aria-hidden="true" /> Team management
                    </span>
                    <h1 className="mt-4 font-display text-4xl font-medium tracking-tight sm:text-5xl">Staff</h1>
                    <p className="mt-2 max-w-xl text-sm leading-6 text-ink-soft sm:text-base">
                        Manage cashier access across <span className="font-semibold text-ink">{businessName || 'your business'}</span>.
                        {' '}Owners are not listed here.
                    </p>
                </div>
                <div className="absolute -right-7 -top-8 hidden h-44 w-44 items-center justify-center rounded-full bg-forest-100/60 text-forest-700 sm:flex">
                    <Users className="h-20 w-20 opacity-70" strokeWidth={1.2} aria-hidden="true" />
                </div>
            </header>

            {error && <Alert>{error}</Alert>}

            {data && (
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                    <div className="flex min-w-0 items-center gap-3 rounded-2xl border border-line bg-surface p-4 shadow-sm">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-forest-50 text-forest-700">
                            <Users className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <div className="min-w-0">
                            <p className="text-xl font-semibold tabular-nums text-ink">{data.length}</p>
                            <p className="truncate text-xs font-medium text-ink-soft sm:text-sm">Total staff</p>
                        </div>
                    </div>
                    <div className="flex min-w-0 items-center gap-3 rounded-2xl border border-line bg-surface p-4 shadow-sm">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-forest-50 text-forest-700">
                            <UserCheck className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <div className="min-w-0">
                            <p className="text-xl font-semibold tabular-nums text-ink">{activeCount}</p>
                            <p className="truncate text-xs font-medium text-ink-soft sm:text-sm">Active accounts</p>
                        </div>
                    </div>
                    <div className="col-span-2 flex min-w-0 items-center gap-3 rounded-2xl border border-line bg-surface p-4 shadow-sm sm:col-span-1">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-forest-50 text-forest-700">
                            <Building2 className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <div className="min-w-0">
                            <p className="text-xl font-semibold tabular-nums text-ink">{businessShops.length}</p>
                            <p className="truncate text-xs font-medium text-ink-soft sm:text-sm">Shops</p>
                        </div>
                    </div>
                </div>
            )}

            <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1.35fr)_minmax(18rem,0.85fr)]">
                <section className="min-w-0 rounded-3xl border border-line bg-surface p-4 shadow-sm sm:p-6">
                    <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line pb-4">
                        <div>
                            <h2 className="font-display text-2xl font-medium">Your team</h2>
                            <p className="mt-1 text-sm text-ink-soft">Cashier accounts and their shop access.</p>
                        </div>
                        {data && (
                            <span className="rounded-full bg-paper px-3 py-1.5 text-sm font-semibold tabular-nums text-ink-soft">
                                {data.length} {data.length === 1 ? 'member' : 'members'}
                            </span>
                        )}
                    </div>

                    {loading && !data && <div className="flex justify-center py-10"><Spinner /></div>}
                    {data && data.length > 0 && (
                        <ul className="mt-5 grid gap-4">
                            {data.map((member) => (
                                <StaffRow key={member.userId} member={member} shops={businessShops} businessId={businessId} onDone={reload} />
                            ))}
                        </ul>
                    )}
                    {data && data.length === 0 && (
                        <div className="mt-5 rounded-2xl border border-dashed border-line-strong bg-paper/60 px-5 py-9 text-center">
                            <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-surface text-forest-700 shadow-sm">
                                <Users className="h-6 w-6" aria-hidden="true" />
                            </span>
                            <h3 className="mt-4 font-semibold text-ink">Your team starts here</h3>
                            <p className="mx-auto mt-1 max-w-xs text-sm leading-6 text-ink-soft">
                                Add a cashier to give your staff their own secure sign-in.
                            </p>
                        </div>
                    )}
                </section>

                <section className="min-w-0 rounded-3xl border border-line bg-surface p-4 shadow-sm sm:p-6">
                    <div className="flex items-start gap-3 border-b border-line pb-4">
                        <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-forest-100 text-forest-700">
                            <Plus className="h-5 w-5" aria-hidden="true" />
                        </span>
                        <div>
                            <h2 className="font-display text-2xl font-medium">Add a cashier</h2>
                            <p className="mt-1 text-sm leading-5 text-ink-soft">Create a sign-in and choose their shop access.</p>
                        </div>
                    </div>
                    <div className="mt-5">
                        {businessShops.length === 0 ? (
                            <div className="rounded-2xl border border-dashed border-line-strong bg-paper/60 p-4 text-sm leading-6 text-ink-soft">
                                Add a shop first on the Shops page, then you can invite a cashier here.
                            </div>
                        ) : (
                            <AddCashier businessId={businessId} shops={businessShops} onDone={reload} />
                        )}
                    </div>
                </section>
            </div>
        </div>
    )
}