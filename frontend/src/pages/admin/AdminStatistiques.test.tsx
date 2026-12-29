import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import type { Statistiques } from '../../api/types'
import { ADMIN, rendre, sessionDe, simulerApi } from '../../test/outils'

const salles = [
  { libelle: 'A101 · Salle de cours A101', total: 12 },
  { libelle: 'AMPHI-1 · Amphithéâtre Ibn Khaldoun', total: 8 },
  { libelle: 'A102 · Salle de cours A102', total: 5 },
]

const statistiques: Statistiques = {
  du: '2026-10-19',
  au: '2026-11-17',
  enAttente: 3,
  prochaines: 7,
  signalementsOuverts: 4,
  total: 25,
  tauxRefus: 12,
  jours: [
    { libelle: '2026-11-10', total: 4 },
    { libelle: '2026-11-11', total: 5 },
    { libelle: '2026-11-12', total: 4 },
    { libelle: '2026-11-13', total: 3 },
    { libelle: '2026-11-14', total: 2 },
    { libelle: '2026-11-16', total: 7 },
  ],
  salles,
  sallesLesPlusDemandees: salles,
  etats: [{ libelle: 'TERMINEE', total: 22 }, { libelle: 'REFUSEE', total: 3 }],
}

function carte(titre: string) {
  const panneau = screen.getByRole('heading', { name: titre }).closest('section')
  if (!panneau) throw new Error(`Section introuvable : ${titre}`)
  return within(panneau)
}

function periodeExportee() {
  const lien = screen.getByRole('link', { name: /exporter.*csv/i }) as HTMLAnchorElement
  const url = new URL(lien.href)
  return { du: url.searchParams.get('du'), au: url.searchParams.get('au') }
}

describe('tableau de bord des statistiques', () => {
  beforeEach(() => {
    vi.spyOn(Date, 'now').mockReturnValue(Date.parse('2026-11-16T23:30:00Z'))
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('utilise des périodes inclusives et exporte uniquement les dates appliquées', async () => {
    const simulation = simulerApi({
      ...sessionDe(ADMIN),
      'GET /api/statistiques': ({ recherche }) => ({
        corps: {
          ...statistiques,
          du: recherche.get('du') ?? statistiques.du,
          au: recherche.get('au') ?? statistiques.au,
        },
      }),
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/tableau-de-bord')

    await screen.findByRole('link', { name: /exporter.*csv/i })
    expect(periodeExportee()).toEqual({ du: '2026-10-19', au: '2026-11-17' })
    await utilisateur.click(screen.getByRole('button', { name: '7 derniers jours' }))
    await waitFor(() => expect(periodeExportee()).toEqual({ du: '2026-11-11', au: '2026-11-17' }))
    expect(simulation.vers('GET', '/api/statistiques').at(-1)?.recherche.toString())
      .toBe('du=2026-11-11&au=2026-11-17')

    fireEvent.change(screen.getByLabelText('Du'), { target: { value: '2026-11-12' } })
    fireEvent.change(screen.getByLabelText('Au'), { target: { value: '2026-11-15' } })
    expect(periodeExportee()).toEqual({ du: '2026-11-11', au: '2026-11-17' })
    await utilisateur.click(screen.getByRole('button', { name: 'Appliquer la période' }))
    await waitFor(() => expect(periodeExportee()).toEqual({ du: '2026-11-12', au: '2026-11-15' }))
  })

  it('affiche cinq lignes par défaut et permet de développer puis de replier le détail', async () => {
    simulerApi({ ...sessionDe(ADMIN), 'GET /api/statistiques': { corps: statistiques } })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/tableau-de-bord')

    await screen.findByRole('heading', { name: 'Détail par jour' })
    const detail = carte('Détail par jour')
    expect(detail.getAllByRole('rowheader')).toHaveLength(5)
    expect(detail.getByText('5 sur 6')).toHaveAttribute('aria-live', 'polite')
    await utilisateur.click(detail.getByRole('button', { name: /voir plus/i }))
    expect(detail.getAllByRole('rowheader')).toHaveLength(6)
    expect(detail.getByText('6 sur 6')).toBeInTheDocument()
    await utilisateur.click(detail.getByRole('button', { name: /voir moins/i }))
    expect(detail.getAllByRole('rowheader')).toHaveLength(5)
  })

  it('filtre le graphique des salles et son tableau avec la même recherche', async () => {
    simulerApi({ ...sessionDe(ADMIN), 'GET /api/statistiques': { corps: statistiques } })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/tableau-de-bord')

    await screen.findByRole('heading', { name: 'Détail par salle' })
    const graphique = carte('Salles les plus demandées')
    expect(graphique.getByText(/A101/)).toBeInTheDocument()
    expect(carte('Détail par salle').getAllByRole('rowheader')).toHaveLength(3)
    await utilisateur.type(screen.getByLabelText('Rechercher une salle'), 'amphitheatre')
    expect(graphique.queryByText(/A101/)).not.toBeInTheDocument()
    expect(graphique.getByText(/Ibn Khaldoun/)).toBeInTheDocument()
    const detail = carte('Détail par salle')
    expect(detail.getAllByRole('rowheader')).toHaveLength(1)
    expect(detail.getByRole('rowheader', { name: /Ibn Khaldoun/ })).toBeInTheDocument()
  })
})
