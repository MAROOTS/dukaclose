import { suggestPassword } from '../lib/password'
import Field from './Field'

/** A temporary password to hand over in person, with a button that suggests a random one. */
export default function PasswordField({
    id,
    label,
    value,
    onChange,
    hint = 'Give this to them in person. They will choose their own at first sign-in.',
}) {
    return (
        <Field id={id} label={label} value={value} onChange={(e) => onChange(e.target.value)} autoComplete="off"
               hint={hint}
               trailing={
                   <button type="button" onClick={() => onChange(suggestPassword())}
                           className="h-9 rounded-lg px-3 text-sm font-semibold text-forest-700 transition-colors hover:bg-forest-50">
                       Suggest
                   </button>
               } />
    )
}
