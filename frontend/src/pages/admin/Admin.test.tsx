import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { App } from '../../App'
import type { Blocage } from '../../api/types'
import { ADMIN, CATALOGUE, SALLE, erreurApi, rendre, reservation, sessionDe, simulerApi } from '../../test/outils'

const espaces = { corps: { content: [SALLE], page: 0, size: 100, totalElements: 1 } }

const blocage: Blocage = {
  id: 5,
  espace: { id: 1, code: 'A101', libelle: 'Salle de cours A101', type: 'SALLE_COURS', categorie: 'Salle de cours' },
  debut: '2026-11-17T07:00:00Z',
  fin: '2026-11-17T19:00:00Z',
  motif: 'Remplacement du vidéoprojecteur',
  creePar: { id: 1, prenom: 'Nadia', nom: 'Tazi', courriel: 'admin@usms.ma' },
  creeLe: '2026-11-16T09:00:00Z',
  leveLe: null,
  reservationsConcernees: [
    reservation({ id: 21, statut: 'ANNULEE', annulableParMoi: false, auteur: { id: 4, prenom: 'Omar', nom: 'Idrissi', courriel: 'omar.idrissi@usms.ma' } }),
  ],
}

describe('blocages de maintenance', () => {
  it('montre les réservations avant de confirmer leur annulation', async () => {
    const simulation = simulerApi({
      ...sessionDe(ADMIN),
      'GET /api/espaces': espaces,
      'GET /api/blocages': { corps: [] },
      'GET /api/blocages/apercu': { corps: blocage.reservationsConcernees.map((r) => ({ ...r, statut: 'CONFIRMEE' })) },
      'POST /api/blocages': { status: 201, corps: blocage },
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/blocages')
    await screen.findByText('Aucun blocage.')
    await utilisateur.selectOptions(screen.getByLabelText('Espace'), '1')
    await utilisateur.type(screen.getByLabelText('Motif'), 'Remplacement du vidéoprojecteur')
    await utilisateur.click(screen.getByRole('button', { name: 'Vérifier les réservations' }))
    const apercu = await screen.findByRole('region', { name: 'Aperçu du blocage' })
    expect(within(apercu).getByText(/Omar Idrissi/)).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/blocages')).toHaveLength(0)
    await utilisateur.click(within(apercu).getByRole('button', { name: 'Confirmer le blocage' }))
    expect(await screen.findByText('Annulée')).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/blocages')[0]?.corps).toMatchObject({
      espaceId: 1, motif: 'Remplacement du vidéoprojecteur', reservationsConfirmees: [21],
    })
  })
})

describe('gestion des espaces', () => {
  it('crée un espace et annonce les erreurs champ par champ', async () => {
    let tentative = 0
    const simulation = simulerApi({
      ...sessionDe(ADMIN),
      ...CATALOGUE,
      'GET /api/espaces': espaces,
      'GET /api/equipements': { corps: [{ id: 1, code: 'VIDEOPROJECTEUR', libelle: 'Vidéoprojecteur' }] },
      'POST /api/espaces': () =>
        ++tentative === 1
          ? erreurApi(400, 'VALIDATION', 'Certains champs sont invalides.', {
              fieldErrors: [{ field: 'batimentId', message: 'Le bâtiment est obligatoire.' }],
            })
          : { status: 201, corps: { ...SALLE, id: 2, code: 'A205' } },
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/espaces')

    await utilisateur.click(await screen.findByRole('button', { name: 'Nouvel espace' }))
    expect(screen.getByRole('heading', { name: 'Nouvel espace' })).toHaveFocus()
    await utilisateur.type(screen.getByLabelText('Code'), 'a205')
    await utilisateur.type(screen.getByLabelText('Libellé'), 'Salle A205')
    const formulaire = screen.getByRole('form', { name: 'Fiche de gestion de l’espace' })
    await utilisateur.selectOptions(within(formulaire).getByLabelText('Catégorie'), '1')
    await utilisateur.selectOptions(within(formulaire).getByLabelText('Bâtiment'), '1')
    await utilisateur.click(screen.getByLabelText('Vidéoprojecteur'))
    await utilisateur.click(screen.getByRole('button', { name: 'Enregistrer' }))

    const batiment = within(formulaire).getByLabelText('Bâtiment')
    expect(batiment).toHaveAttribute('aria-invalid', 'true')
    expect(batiment).toHaveAccessibleDescription('Le bâtiment est obligatoire.')

    await utilisateur.selectOptions(batiment, '3')
    await utilisateur.click(screen.getByRole('button', { name: 'Enregistrer' }))

    expect(await screen.findByText('Espace A205 créé.')).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/espaces').at(-1)?.corps).toMatchObject({
      code: 'a205',
      libelle: 'Salle A205',
      batimentId: 3,
      categorieId: 1,
      statut: 'ACTIF',
      equipementIds: [1],
    })
  })

  it('préremplit le formulaire pour modifier un espace', async () => {
    const simulation = simulerApi({
      ...sessionDe(ADMIN),
      ...CATALOGUE,
      'GET /api/espaces': espaces,
      'GET /api/equipements': { corps: [] },
      'PUT /api/espaces/1': { corps: { ...SALLE, actif: false, statut: 'MAINTENANCE' } },
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/admin/espaces')

    await utilisateur.click(await screen.findByRole('button', { name: "Modifier l'espace A101" }))
    expect(screen.getByLabelText('Code')).toHaveValue('A101')
    expect(screen.getByLabelText('Capacité')).toHaveValue(40)
    await utilisateur.selectOptions(within(screen.getByRole('form', { name: 'Fiche de gestion de l’espace' })).getByLabelText('État'), 'MAINTENANCE')
    await utilisateur.click(screen.getByRole('button', { name: 'Enregistrer' }))

    expect(await screen.findByText('Espace A101 enregistré.')).toBeInTheDocument()
    expect(simulation.vers('PUT', '/api/espaces/1')[0]?.corps).toMatchObject({ code: 'A101', statut: 'MAINTENANCE' })
  })
})
