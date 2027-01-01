import { useState } from 'react'

export const LANGUAGES = [{ value: 'sw', label: 'Kiswahili' }, { value: 'en', label: 'English' }]

/** 'sw' or 'en', remembered on this phone under the given key. Losing it costs one tap. */
export function useSavedLanguage(key) {
    const [language, setLanguage] = useState(() => {
        try { return localStorage.getItem(key) === 'en' ? 'en' : 'sw' } catch { return 'sw' }
    })
    function choose(value) {
        setLanguage(value)
        try { localStorage.setItem(key, value) } catch { /* private window: ask again next time */ }
    }
    return [language, choose]
}
