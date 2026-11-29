import 'vuetify/styles'
import '@mdi/font/css/materialdesignicons.css'
import { createVuetify } from 'vuetify'
import { aliases, mdi } from 'vuetify/iconsets/mdi'

const light = {
  dark: false,
  colors: {
    primary: '#3457D5',
    secondary: '#5C6B84',
    background: '#F5F6F8',
    surface: '#FFFFFF',
    'surface-variant': '#EDF0F4',
    outline: '#DCE1E8',
    'on-surface': '#1A1D23',
    'on-surface-variant': '#5F6B7A',
    error: '#C62828',
    warning: '#B26A00',
    success: '#2E7D32',
    info: '#1565C0',
  },
}

const dark = {
  dark: true,
  colors: {
    primary: '#8AA4FF',
    secondary: '#A0A9B7',
    background: '#0E1116',
    surface: '#161A21',
    'surface-variant': '#1E242D',
    outline: '#2A313C',
    'on-surface': '#E7EAF0',
    'on-surface-variant': '#A0A9B7',
    error: '#EF9A9A',
    warning: '#FFCC80',
    success: '#A5D6A7',
    info: '#90CAF9',
  },
}

export default createVuetify({
  theme: {
    defaultTheme: 'light',
    themes: { light, dark },
  },
  icons: {
    defaultSet: 'mdi',
    aliases,
    sets: { mdi },
  },
  defaults: {
    VBtn: { variant: 'flat', height: 36, rounded: 'lg' },
    VTextField: { variant: 'outlined', density: 'comfortable' },
    VCard: { rounded: 'xl', elevation: 0 },
  },
})
