import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { configure } from '@testing-library/dom'
import { afterEach, vi } from 'vitest'

configure({ asyncUtilTimeout: 5000 })

// Fuseau volontairement extrême (UTC+14) pour la machine qui exécute les tests : la moindre
// utilisation de l'heure locale du « navigateur » décalerait une date d'un jour et ferait
// échouer les tests. L'heure du campus ne doit venir que des décalages servis par l'API.
process.env.TZ = 'Pacific/Kiritimati'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
})
