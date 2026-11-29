// No look-alike characters (0/O, 1/l/I), so a password read out loud or copied by hand survives.
const ALPHABET = 'abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'
const LIMIT = 256 - (256 % ALPHABET.length) // reject bytes above this, so every character is equally likely

/** A random temporary password for an owner to hand over. */
export function suggestPassword(length = 10) {
    const chars = []
    while (chars.length < length) {
        const bytes = new Uint8Array(length * 2)
        crypto.getRandomValues(bytes)
        for (const b of bytes) {
            if (b < LIMIT && chars.length < length) chars.push(ALPHABET[b % ALPHABET.length])
        }
    }
    return chars.join('')
}