import { fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AMPHI, CATALOGUE, SALLE, SALMA, rendre, sessionDe, simulerApi } from '../test/outils'
import { Gabarit } from '../composants/Gabarit'
import { Espaces } from './Espaces'
import { Route, Routes } from 'react-router-dom'

function page() {
  return rendre(
    <Routes>
      <Route element={<Gabarit />}>
        <Route path="/espaces" element={<Espaces />} />
      </Route>
    </Routes>,
    '/espaces',
  )
}

const routes = (contenu = [SALLE, AMPHI]) => ({
  ...sessionDe(SALMA),
  ...CATALOGUE,
  'GET /api/espaces': { corps: { content: contenu, page: 0, size: 12, totalElements: contenu.length } },
})

describe('recherche d’espaces', () => {
  beforeEach(() => vi.spyOn(Date, 'now').mockReturnValue(Date.parse('2026-11-16T07:00:00Z')))
  afterEach(() => vi.restoreAllMocks())
  it('montre les espaces actifs et distingue une salle en maintenance', async () => {
    simulerApi(routes([SALLE, { ...AMPHI, statut: 'MAINTENANCE', actif: false, reservableParMoi: false, motifNonReservable: 'Cet espace est en maintenance.' }]))
    page()
    const amphi = (await screen.findByRole('link', { name: /Amphithéâtre Ibn/ })).closest('li')!
    expect(within(amphi).getByText('En maintenance')).toBeInTheDocument()
    expect(within(amphi).getByText('Non réservable')).toBeInTheDocument()
    const salle = screen.getByRole('link', { name: /Salle de cours A101/ }).closest('li')!
    expect(within(salle).getByText('Actif')).toBeInTheDocument()
  })

  it('annonce le nombre de résultats', async () => {
    simulerApi(routes())
    page()

    expect(await screen.findByText('2 espaces')).toHaveAttribute('role', 'status')
  })

  it('envoie les filtres saisis, à la touche Entrée', async () => {
    const simulation = simulerApi(routes())
    const utilisateur = userEvent.setup()
    page()
    await screen.findByText('2 espaces')

    await utilisateur.selectOptions(screen.getByLabelText('Catégorie'), '3')
    await utilisateur.selectOptions(screen.getByLabelText('Bâtiment'), '3')
    await utilisateur.type(screen.getByLabelText('Capacité minimale'), '100{Enter}')

    const dernier = simulation.vers('GET', '/api/espaces').at(-1)!
    expect(dernier.recherche.get('categorieId')).toBe('3')
    expect(dernier.recherche.get('batimentId')).toBe('3')
    expect(dernier.recherche.get('capaciteMin')).toBe('100')
    expect(dernier.recherche.has('debut')).toBe(false)
  })

  it('filtre par équipements, puis réinitialise', async () => {
    const simulation = simulerApi(routes())
    const utilisateur = userEvent.setup()
    page()
    await utilisateur.click(await screen.findByLabelText('Vidéoprojecteur'))
    await utilisateur.click(screen.getByLabelText('Tableau blanc'))
    await utilisateur.click(screen.getByRole('button', { name: 'Rechercher' }))

    expect(simulation.vers('GET', '/api/espaces').at(-1)!.recherche.get('equipementIds')).toBe('1,2')

    await utilisateur.click(screen.getByRole('button', { name: 'Réinitialiser' }))
    expect(screen.getByLabelText('Vidéoprojecteur')).not.toBeChecked()
    expect(simulation.vers('GET', '/api/espaces').at(-1)!.recherche.has('equipementIds')).toBe(false)
  })

  it('convertit le créneau de disponibilité avec le décalage servi par le serveur', async () => {
    const simulation = simulerApi(routes([SALLE]))
    const utilisateur = userEvent.setup()
    page()
    await screen.findByText('1 espace')

    fireEvent.change(screen.getByLabelText('Date'), { target: { value: '2026-11-17' } })
    await utilisateur.selectOptions(screen.getByLabelText('Début'), '10:00')
    await utilisateur.selectOptions(screen.getByLabelText('Fin'), '11:30')
    await utilisateur.click(screen.getByRole('button', { name: 'Rechercher' }))

    // Campus à UTC+1 dans ce test : 10 h - 11 h 30 au campus = 09:00 - 10:30 UTC.
    const dernier = simulation.vers('GET', '/api/espaces').at(-1)!
    expect(dernier.recherche.get('debut')).toBe('2026-11-17T09:00:00.000Z')
    expect(dernier.recherche.get('fin')).toBe('2026-11-17T10:30:00.000Z')
    expect(await screen.findByText(/1 espace libre le mardi 17 novembre 2026, de 10 h à 11 h 30/)).toBeInTheDocument()
    // Le lien vers la fiche emporte le créneau, pour ne pas le ressaisir.
    expect(screen.getByRole('link', { name: /A101/ })).toHaveAttribute(
      'href',
      '/espaces/1?date=2026-11-17&debut=10:00&fin=11:30',
    )
  })

  it('refuse un créneau de disponibilité incomplet, et l’annonce', async () => {
    const simulation = simulerApi(routes())
    const utilisateur = userEvent.setup()
    page()
    await screen.findByText('2 espaces')
    const avant = simulation.vers('GET', '/api/espaces').length

    fireEvent.change(screen.getByLabelText('Date'), { target: { value: '2026-11-17' } })
    await utilisateur.click(screen.getByRole('button', { name: 'Rechercher' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(/indiquez la date, le début et la fin/)
    expect(simulation.vers('GET', '/api/espaces')).toHaveLength(avant)
  })
})
