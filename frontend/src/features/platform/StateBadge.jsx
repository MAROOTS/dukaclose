import { stateLabel, stateTone } from '../../lib/subscription'

export default function StateBadge({ state, billingExempt = false }) {
    return (
        <span className={`inline-block whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-semibold ${stateTone(state)}`}>
            {stateLabel(state, billingExempt)}
        </span>
    )
}
