import { useState } from 'react'
import api, { errorMessage } from '../../api/client'
import { useGet } from '../../hooks/useGet'
import { SETTINGS } from '../../lib/platform'
import Alert from '../../ui/Alert'
import Button from '../../ui/Button'
import Field from '../../ui/Field'
import Notice from '../../ui/Notice'
import Segmented from '../../ui/Segmented'
import Spinner from '../../ui/Spinner'

function SettingCard({ setting, current, onSaved }) {
    const [value, setValue] = useState(current)
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState('')
    const [saved, setSaved] = useState(false)
    const changed = value.trim() !== current

    function change(next) {
        setValue(next)
        setSaved(false)
        setError('')
    }

    async function submit(event) {
        event.preventDefault()
        if (saving || !changed) return
        if (setting.unit) {
            const n = Number(value)
            if (!(value.trim() !== '' && Number.isInteger(n) && n >= setting.min && n <= setting.max)) {
                return setError(`Enter a whole number of days from ${setting.min} to ${setting.max}.`)
            }
        }
        setSaving(true)
        try {
            await api.put(`/platform/settings/${setting.key}`, { value: value.trim() })
            setSaved(true)
            await onSaved()
        } catch (err) {
            setError(errorMessage(err, 'Could not save the setting. Nothing was changed.'))
        } finally {
            setSaving(false)
        }
    }

    return (
        <li className="rounded-2xl border border-line bg-surface p-4 sm:p-5">
            <form onSubmit={submit} className="space-y-4">
                {setting.options ? (
                    <div>
                        <p className="mb-1.5 text-sm font-medium">{setting.label}</p>
                        <Segmented label={setting.label} options={setting.options} value={value} onChange={change} />
                        <p className="mt-1.5 text-sm text-ink-soft">{setting.hint}</p>
                    </div>
                ) : (
                    <Field id={`setting-${setting.key}`} label={`${setting.label} (${setting.unit})`} type="number"
                           inputMode="numeric" min={setting.min} max={setting.max} value={value}
                           onChange={(e) => change(e.target.value)} hint={setting.hint} />
                )}
                {error && <Alert>{error}</Alert>}
                {saved && <Notice>Saved.</Notice>}
                <Button type="submit" variant="quiet" className="border border-line-strong" disabled={!changed} loading={saving}>
                    Save
                </Button>
            </form>
        </li>
    )
}

export default function SettingsPage() {
    const { data, loading, error, reload } = useGet('/platform/settings')

    return (
        <div>
            <h1 className="font-display text-4xl font-medium tracking-tight">Settings</h1>
            <p className="mt-2 text-ink-soft">The defaults for every client. Each change is kept in the history.</p>
            {error && <div className="mt-6"><Alert>{error}</Alert></div>}
            {loading && !data && <Spinner />}
            {data && (
                <ul className="mt-8 space-y-4">
                    {SETTINGS.filter((s) => data[s.key] !== undefined).map((s) => (
                        <SettingCard key={s.key} setting={s} current={data[s.key]} onSaved={reload} />
                    ))}
                </ul>
            )}
        </div>
    )
}
