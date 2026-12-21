import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { useGet } from '../../hooks/useGet'
import { formatKsh } from '../../lib/money'
import { suggestPassword } from '../../lib/password'
import { isValidPhone, normalisePhone } from '../../lib/phone'
import Alert from '../../ui/Alert'
import BackLink from '../../ui/BackLink'
import Button from '../../ui/Button'
import Field, { SelectField } from '../../ui/Field'
import PasswordField from '../../ui/PasswordField'

/** Onboarding a client by hand: approved at once, their trial starting today. */
export default function NewClientPage() {
    const navigate = useNavigate()
    const plans = useGet('/platform/plans')
    const settings = useGet('/platform/settings')
    const [businessName, setBusinessName] = useState('')
    const [ownerName, setOwnerName] = useState('')
    const [phone, setPhone] = useState('')
    const [password, setPassword] = useState(() => suggestPassword())
    const [planCode, setPlanCode] = useState('')
    const [trialDays, setTrialDays] = useState('')
    const [billingExempt, setBillingExempt] = useState(false)
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState('')

    const choices = (plans.data ?? []).filter((p) => p.active)
    const plan = planCode || choices[0]?.code || ''
    const usualTrial = settings.data?.trial_days

    async function handleSubmit(event) {
        event.preventDefault()
        if (submitting) return
        setError('')
        if (!businessName.trim()) return setError('Enter the business name.')
        if (!ownerName.trim()) return setError("Enter the owner's name.")
        if (!isValidPhone(phone)) return setError('Enter a Kenyan phone number, like 0712 345 678.')
        if (password.length < 8) return setError('The temporary password needs at least 8 characters.')
        if (!plan) return setError('Choose a plan.')
        const days = trialDays.trim() === '' ? null : Number(trialDays)
        if (days !== null && !(Number.isInteger(days) && days >= 0 && days <= 90)) {
            return setError('The trial must be a whole number of days from 0 to 90, or empty for the usual length.')
        }

        setSubmitting(true)
        try {
            const { data } = await api.post('/platform/clients', {
                businessName: businessName.trim(),
                ownerName: ownerName.trim(),
                ownerPhone: phone,
                temporaryPassword: password,
                planCode: plan,
                trialDays: days,
                billingExempt,
            })
            navigate(`/platform/clients/${data.summary.businessId}`, {
                replace: true,
                state: { handoff: { name: ownerName.trim(), phone: normalisePhone(phone), password } },
            })
        } catch (err) {
            setError(errorMessage(err, 'Could not create the client. Nothing was saved.'))
            setSubmitting(false)
        }
    }

    return (
        <div>
            <BackLink to="/platform">All clients</BackLink>
            <h1 className="mt-4 font-display text-4xl font-medium tracking-tight">New client</h1>
            <p className="mt-2 text-ink-soft">
                For a shop you are signing up yourself. They are approved at once and their trial starts today.
            </p>

            <form onSubmit={handleSubmit} className="mt-8 max-w-md space-y-5">
                <Field id="new-business" label="Business name" maxLength={150} value={businessName}
                       onChange={(e) => setBusinessName(e.target.value)} placeholder="e.g. Mama Mboga Stores" />
                <Field id="new-owner" label="Owner's name" maxLength={120} value={ownerName}
                       onChange={(e) => setOwnerName(e.target.value)} />
                <Field id="new-phone" label="Owner's phone number" type="tel" inputMode="tel" placeholder="0712 345 678"
                       hint="They sign in with this number." value={phone} onChange={(e) => setPhone(e.target.value)} />
                <PasswordField id="new-password" label="Temporary password" value={password} onChange={setPassword} />

                {plans.error && <Alert>{plans.error}</Alert>}
                <SelectField id="new-plan" label="Plan" value={plan} onChange={(e) => setPlanCode(e.target.value)}>
                    {choices.map((p) => (
                        <option key={p.code} value={p.code}>
                            {p.name}: {p.maxShops === null ? 'no shop limit' : `${p.maxShops} ${p.maxShops === 1 ? 'shop' : 'shops'}`}
                            {p.monthlyPriceMinor !== null ? `, ${formatKsh(p.monthlyPriceMinor)} a month` : ''}
                        </option>
                    ))}
                </SelectField>

                <Field id="new-trial" label="Free trial (days)" type="number" inputMode="numeric" min={0} max={90}
                       value={trialDays} onChange={(e) => setTrialDays(e.target.value)}
                       placeholder={usualTrial ?? ''}
                       hint={usualTrial ? `Leave empty for the usual ${usualTrial} days.` : 'Leave empty for the usual length.'} />

                <label className={`flex cursor-pointer items-start gap-3 rounded-xl border p-3 text-sm transition-colors ${
                    billingExempt ? 'border-forest-100 bg-forest-50/70' : 'border-line bg-surface hover:border-line-strong'
                }`}>
                    <input type="checkbox" checked={billingExempt} onChange={(e) => setBillingExempt(e.target.checked)}
                           className="mt-0.5 h-4 w-4 shrink-0 rounded border-line-strong accent-forest-600" />
                    <span>
                        <span className="block font-medium">Never bill this client</span>
                        <span className="block text-ink-soft">For family, friends or a pilot shop. They are never limited by dates.</span>
                    </span>
                </label>

                {error && <Alert>{error}</Alert>}
                <Button type="submit" loading={submitting}>Create client</Button>
            </form>
        </div>
    )
}
