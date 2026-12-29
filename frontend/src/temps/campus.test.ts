import { describe, expect, it } from 'vitest'
import type { PeriodeDecalage } from '../api/types'
import {
  ajouterJours,
  aujourdHui,
  creneauEnClair,
  dateCampus,
  dateEnClair,
  decalageA,
  decalageEnClair,
  depuisCampus,
  heureCampus,
  heureEnClair,
  heuresEntre,
} from './campus'

// Le cas réel du Maroc : UTC+1 jusqu'au 20 septembre 2026 à 02:00 UTC, UTC+0 ensuite.
const MAROC: PeriodeDecalage[] = [
  { aPartirDe: '2025-11-16T00:00:00Z', decalageMinutes: 60 },
  { aPartirDe: '2026-09-20T02:00:00Z', decalageMinutes: 0 },
]

describe('heure du campus', () => {
  it("la machine de test n'est pas au fuseau du campus, pour que toute fuite d'heure locale se voie", () => {
    expect(new Date(Date.UTC(2026, 10, 17, 12)).getTimezoneOffset()).toBe(-14 * 60)
  })

  it('choisit le décalage de la période qui contient l’instant', () => {
    expect(decalageA(Date.parse('2026-07-01T12:00:00Z'), MAROC)).toBe(60)
    expect(decalageA(Date.parse('2026-09-20T01:59:59Z'), MAROC)).toBe(60)
    expect(decalageA(Date.parse('2026-09-20T02:00:00Z'), MAROC)).toBe(0)
    expect(decalageA(Date.parse('2026-11-17T12:00:00Z'), MAROC)).toBe(0)
    // Avant la première période connue : on garde le premier décalage plutôt que d'inventer.
    expect(decalageA(Date.parse('2020-01-01T00:00:00Z'), MAROC)).toBe(60)
  })

  it('affiche un instant UTC en heure du campus, avant et après le changement', () => {
    expect(heureCampus('2026-07-01T09:00:00Z', MAROC)).toBe('10:00')
    expect(heureCampus('2026-11-17T09:00:00Z', MAROC)).toBe('09:00')
    expect(dateCampus('2026-07-01T23:30:00Z', MAROC)).toBe('2026-07-02')
    expect(dateCampus('2026-11-17T23:30:00Z', MAROC)).toBe('2026-11-17')
  })

  it('convertit une saisie en heure du campus vers UTC, avant et après le changement', () => {
    expect(depuisCampus('2026-07-01', '10:00', MAROC)).toBe('2026-07-01T09:00:00.000Z')
    expect(depuisCampus('2026-11-17', '10:00', MAROC)).toBe('2026-11-17T10:00:00.000Z')
    // Juste après la bascule : 02:30 locales (UTC+0) le 20 septembre.
    expect(depuisCampus('2026-09-20', '02:30', MAROC)).toBe('2026-09-20T02:30:00.000Z')
    // La veille au soir, encore à UTC+1.
    expect(depuisCampus('2026-09-19', '22:00', MAROC)).toBe('2026-09-19T21:00:00.000Z')
  })

  it('fait l’aller-retour sans perte de chaque côté du changement', () => {
    for (const [date, heure] of [
      ['2026-03-10', '08:00'],
      ['2026-09-19', '19:45'],
      ['2026-09-21', '08:15'],
      ['2026-12-31', '20:00'],
    ] as const) {
      const iso = depuisCampus(date, heure, MAROC)
      expect(dateCampus(iso, MAROC)).toBe(date)
      expect(heureCampus(iso, MAROC)).toBe(heure)
    }
  })

  it('écrit les dates et les créneaux en français', () => {
    expect(dateEnClair('2026-11-17')).toBe('mardi 17 novembre 2026')
    expect(dateEnClair('2026-12-01')).toBe('mardi 1er décembre 2026')
    expect(heureEnClair('08:00')).toBe('8 h')
    expect(heureEnClair('18:30')).toBe('18 h 30')
    expect(creneauEnClair('2026-11-17T10:00:00Z', '2026-11-17T11:30:00Z', MAROC)).toBe(
      'mardi 17 novembre 2026, de 10 h à 11 h 30',
    )
    expect(creneauEnClair('2026-11-20T18:00:00Z', '2026-11-23T07:30:00Z', MAROC)).toBe(
      'du vendredi 20 novembre 2026 à 18 h au lundi 23 novembre 2026 à 7 h 30',
    )
    expect(decalageEnClair(0)).toBe('UTC+00:00')
    expect(decalageEnClair(60)).toBe('UTC+01:00')
  })

  it('calcule le jour du campus et les jours suivants sans heure locale', () => {
    expect(aujourdHui(MAROC, Date.parse('2026-07-01T23:30:00Z'))).toBe('2026-07-02')
    expect(aujourdHui(MAROC, Date.parse('2026-11-17T23:30:00Z'))).toBe('2026-11-17')
    expect(ajouterJours('2026-11-30', 1)).toBe('2026-12-01')
    expect(ajouterJours('2026-12-31', 1)).toBe('2027-01-01')
    expect(ajouterJours('2026-11-17', 30)).toBe('2026-12-17')
  })

  it('propose les heures au pas demandé, bornes comprises', () => {
    expect(heuresEntre('08:00', '09:00', 15)).toEqual(['08:00', '08:15', '08:30', '08:45', '09:00'])
    expect(heuresEntre('19:30', '20:00', 30)).toEqual(['19:30', '20:00'])
    expect(heuresEntre('10:00', '09:00', 15)).toEqual([])
  })
})
