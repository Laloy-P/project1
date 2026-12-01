import { PersonalDataType } from './document';

export interface PersonalDataTypeStyle {
  /** French label shown to the person. */
  label: string;
  /** Frame and swatch colour, distinct for each Personal Data Type. */
  color: string;
}

export const PERSONAL_DATA_TYPES: Record<PersonalDataType, PersonalDataTypeStyle> = {
  IBAN: { label: 'IBAN', color: '#2f5bd3' },
  NIR: { label: 'NIR', color: '#b4237a' },
  CARD: { label: 'Carte bancaire', color: '#c2410c' },
  SIRET: { label: 'SIRET', color: '#0f766e' },
  EMAIL: { label: 'E-mail', color: '#7c3aed' },
  PHONE: { label: 'Téléphone', color: '#8a6a00' },
};
