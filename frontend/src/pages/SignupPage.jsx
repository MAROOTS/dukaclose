import { useState } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { Check, Eye, EyeOff, Lock, Phone, Store, User } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import { errorMessage } from '../api/client'
import { useGet } from '../hooks/useGet'
import { isValidPhone } from '../lib/phone'
import { SUPPORT_PHONE } from '../lib/subscription'
import Alert from '../ui/Alert'
import Button from '../ui/Button'
import Field from '../ui/Field'
import Logo from '../ui/Logo'
import Spinner from '../ui/Spinner'

const SITE = 'https://digiduka.co.ke'

const shopsText = (max) => (max === null || max === undefined ? 'Any number of shops' : max === 1 ? '1 shop' : `Up to ${max} shops`)

function PlanChoice({ plans, value, onChange }) {
    return (
        <fieldset>
            <legend className="mb-1.5 block text-sm font-medium text-ink">Plan</legend>
            <div className="grid gap-2 sm:grid-cols-3">
                {plans.map((plan) => {
                    const chosen = plan.code === value
                    return (
                        <label key={plan.code}
                               className={`relative flex cursor-pointer flex-col rounded-xl border p-3.5 transition-colors has-[:focus-visible]:ring-4 has-[:focus-visible]:ring-forest-600/15 ${
                                   chosen ? 'border-forest-600 bg-forest-50' : 'border-line-strong bg-surface hover:bg-ink/[0.03]'
                               }`}>
                            <input type="radio" name="plan" value={plan.code} checked={chosen}
                                   onChange={() => onChange(plan.code)} className="sr-only" />
                            <span className="flex items-center justify-between gap-2 font-semibold text-ink">
                                {plan.name}
                                {chosen && <Check className="h-4 w-4 text-forest-700" aria-hidden="true" />}
                            </span>
                            <span className="mt-0.5 text-sm text-ink-soft">{shopsText(plan.maxShops)}</span>
                        </label>
                    )
                })}
            </div>
            <p className="mt-1.5 text-sm text-ink-soft">
                We tell you the price when we call. You can change plan later.
            </p>
        </fieldset>
    )
}

/** A shop owner opens their own account. It waits for approval, or starts the trial at once (a platform setting). */
export default function SignupPage() {
    const { me, signup } = useAuth()
    const options = useGet('/signup/options')
    const [params] = useSearchParams()
    // digiduka.co.ke links here with ?plan=GROWTH from its pricing cards
    const [form, setForm] = useState({ businessName: '', ownerName: '', phone: '', password: '',
        planCode: (params.get('plan') ?? '').toUpperCase() })
    const [acceptTerms, setAcceptTerms] = useState(false)
    const [showPassword, setShowPassword] = useState(false)
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')

    if (me) return <Navigate to="/" replace />

    const plans = options.data?.plans ?? []
    const planCode = plans.some((p) => p.code === form.planCode) ? form.planCode : plans[0]?.code ?? ''
    const set = (key) => (event) => setForm((f) => ({ ...f, [key]: event.target.value }))

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        if (!form.businessName.trim() || !form.ownerName.trim()) return setError('Fill in your shop name and your name.')
        if (!isValidPhone(form.phone)) return setError('Enter a valid Kenyan phone number, for example 0712 345 678.')
        if (form.password.length < 8) return setError('Choose a password of at least 8 characters.')
        if (!acceptTerms) return setError('Tick the box to accept the terms and the privacy policy.')
        setSubmitting(true)
        try {
            await signup({ ...form, planCode, acceptTerms })     // signed in: the app takes over from here
        } catch (err) {
            setError(errorMessage(err, 'Could not create your account. Please try again.'))
            setSubmitting(false)
        }
    }

    const waits = options.data?.approvalRequired ?? true
    const trialDays = options.data?.trialDays

    return (
        <div className="grid min-h-dvh lg:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)]">
            <aside className="ledger-lines relative overflow-hidden bg-forest-800 py-6 pl-16 pr-6 text-white lg:flex lg:flex-col lg:justify-between lg:py-14 lg:pl-28 lg:pr-14">
                <span aria-hidden="true" className="absolute inset-y-0 left-10 w-px bg-brass-500/60 lg:left-20" />
                <div className="relative flex items-center gap-3">
                    <Logo size={36} onDark />
                    <span className="font-display text-2xl font-medium">Duka Close</span>
                </div>

                <div className="relative hidden max-w-md lg:block">
                    <p className="font-display text-5xl font-medium leading-[1.08] tracking-tight">
                        Start your evening book.
                    </p>
                    <ol className="mt-8 space-y-4 text-lg leading-relaxed text-white/75">
                        <li><span className="mr-2 font-semibold text-brass-500">1.</span>Tell us about your shop.</li>
                        {waits && (
                            <li><span className="mr-2 font-semibold text-brass-500">2.</span>We call you to say hello and set you up.</li>
                        )}
                        <li>
                            <span className="mr-2 font-semibold text-brass-500">{waits ? '3.' : '2.'}</span>
                            Your free trial{trialDays ? ` of ${trialDays} days` : ''} starts{waits ? ' once we have spoken' : ' at once'}.
                        </li>
                    </ol>
                </div>

                <p className="relative hidden text-sm text-white/50 lg:block">Made for the duka counter.</p>
            </aside>

            <main className="flex items-center justify-center px-5 py-12 lg:px-16">
                <div className="w-full max-w-lg">
                    <h1 className="font-display text-4xl font-medium tracking-tight text-ink">Create your account</h1>
                    <p className="mt-2 text-ink-soft">
                        {waits
                            ? 'Free to try. We will call you before your trial starts.'
                            : `Free to try${trialDays ? ` for ${trialDays} days` : ''}. No payment now.`}
                    </p>

                    {options.loading && !options.data ? (
                        <Spinner className="mt-10" />
                    ) : options.error && !options.data ? (
                        <div className="mt-8"><Alert>{options.error}</Alert></div>
                    ) : (
                        <form onSubmit={handleSubmit} className="mt-8 space-y-5" noValidate>
                            <Field id="business" label="Shop or business name" icon={Store} required maxLength={150}
                                   autoComplete="organization" placeholder="Mama Njeri Shop"
                                   value={form.businessName} onChange={set('businessName')} />
                            <Field id="owner" label="Your name" icon={User} required maxLength={120}
                                   autoComplete="name" placeholder="Njeri Wambui"
                                   value={form.ownerName} onChange={set('ownerName')} />
                            <Field id="phone" label="Your phone number" icon={Phone} type="tel" inputMode="tel" required
                                   autoComplete="tel" placeholder="0712 345 678" maxLength={20}
                                   hint="You sign in with this number."
                                   value={form.phone} onChange={set('phone')} />
                            <Field id="password" label="Choose a password" icon={Lock} required maxLength={72}
                                   type={showPassword ? 'text' : 'password'} autoComplete="new-password"
                                   hint="At least 8 characters. Not your phone number or your name."
                                   value={form.password} onChange={set('password')}
                                   trailing={
                                       <button type="button" onClick={() => setShowPassword((v) => !v)}
                                               aria-label={showPassword ? 'Hide password' : 'Show password'}
                                               className="flex h-9 w-9 items-center justify-center rounded-lg text-ink-faint hover:bg-ink/5 hover:text-ink">
                                           {showPassword ? <EyeOff className="h-[18px] w-[18px]" /> : <Eye className="h-[18px] w-[18px]" />}
                                       </button>
                                   } />

                            {plans.length > 0 && (
                                <PlanChoice plans={plans} value={planCode} onChange={(code) => setForm((f) => ({ ...f, planCode: code }))} />
                            )}

                            <label className="flex cursor-pointer items-start gap-3 text-sm text-ink">
                                <input type="checkbox" checked={acceptTerms} onChange={(e) => setAcceptTerms(e.target.checked)}
                                       className="mt-0.5 h-5 w-5 shrink-0 accent-forest-700" />
                                <span>
                                    I accept the{' '}
                                    <a href={`${SITE}/terms/`} target="_blank" rel="noreferrer" className="font-medium text-forest-700 underline">terms</a>
                                    {' '}and the{' '}
                                    <a href={`${SITE}/privacy/`} target="_blank" rel="noreferrer" className="font-medium text-forest-700 underline">privacy policy</a>.
                                </span>
                            </label>

                            {error && <Alert>{error}</Alert>}

                            <Button type="submit" loading={submitting} className="w-full">
                                {submitting ? 'Creating your account…' : 'Create my account'}
                            </Button>
                        </form>
                    )}

                    <p className="mt-8 text-sm text-ink-soft">
                        Already have an account?{' '}
                        <Link to="/login" className="font-medium text-forest-700 hover:underline">Sign in</Link>
                    </p>
                    {SUPPORT_PHONE && (
                        <p className="mt-2 text-sm text-ink-soft">
                            Rather talk to someone? Call or WhatsApp{' '}
                            <a href={`tel:${SUPPORT_PHONE}`} className="font-medium text-forest-700 hover:underline">{SUPPORT_PHONE}</a>.
                        </p>
                    )}
                </div>
            </main>
        </div>
    )
}
