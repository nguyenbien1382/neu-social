import { alpha, createTheme } from '@mui/material/styles';

/**
 * Design tokens of the "Modern Campus" look. Everything visual comes from here: pages and components
 * use theme values (primary.main, text.secondary, divider, surface.sage...) and never hard-code a hex.
 */
export const tokens = {
  navy: '#243B53',        // navigation, headings, important elements
  teal: '#2A9D8F',        // brand accent: icons, indicators, focus rings, selected states
  tealDark: '#217F74',    // teal that carries text: filled buttons and links (4.8:1 against white)
  tealDeep: '#1B6B62',    // hover of the above
  cream: '#FAF8F3',       // page background
  sage: '#E5F0E9',        // subtle highlights and secondary surfaces
  white: '#FFFFFF',       // cards and content surfaces
  charcoal: '#334155',    // body text
  gray: '#64748B',        // secondary text and metadata
  border: '#E2E8F0',      // separators and outlines
};

const FONT = '"Inter", system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif';

// Four soft, navy-tinted shadow levels instead of Material's 24 grey ones
const SHADOW = {
  xs: '0 1px 2px rgba(36, 59, 83, 0.05)',
  sm: '0 1px 2px rgba(36, 59, 83, 0.04), 0 2px 8px rgba(36, 59, 83, 0.06)',
  md: '0 4px 6px -2px rgba(36, 59, 83, 0.05), 0 12px 28px -6px rgba(36, 59, 83, 0.16)',
  lg: '0 8px 12px -4px rgba(36, 59, 83, 0.06), 0 24px 56px -12px rgba(36, 59, 83, 0.28)',
};
const shadows = [
  'none',
  ...Array(2).fill(SHADOW.xs), ...Array(4).fill(SHADOW.sm),
  ...Array(10).fill(SHADOW.md), ...Array(8).fill(SHADOW.lg),
];

// Derived shades used in more than one place below (and exposed on the palette for components)
const SAGE_HOVER = '#D9E9DF';
const ERROR_SOFT = '#FBE6E3';
const BADGE_RED = '#D9534A';

const focusRing = { outline: `2px solid ${tokens.teal}`, outlineOffset: 2 };
const EASE = '160ms cubic-bezier(0.4, 0, 0.2, 1)';

const theme = createTheme({
  palette: {
    mode: 'light',
    primary: { main: tokens.teal, dark: tokens.tealDark, light: '#5DB8AD', contrastText: tokens.white },
    secondary: { main: tokens.navy, dark: '#1A2C40', light: '#486581', contrastText: tokens.white },
    error: { main: '#C8463C', light: BADGE_RED, contrastText: tokens.white },   // light = count badges
    warning: { main: '#C77A1A', contrastText: tokens.white },
    success: { main: '#2F8F5B', contrastText: tokens.white },
    info: { main: '#3D6E96', contrastText: tokens.white },
    text: { primary: tokens.charcoal, secondary: tokens.gray, disabled: '#94A3B8' },
    background: { default: tokens.cream, paper: tokens.white },
    divider: tokens.border,
    // Extra surfaces: sx={{ bgcolor: 'surface.sage' }}
    surface: {
      sage: tokens.sage,
      sageHover: SAGE_HOVER,                    // hover / pressed state of a sage surface
      muted: '#F4F6F4',                         // quiet grey-green: comment bubbles, chat background
      errorSoft: ERROR_SOFT,                    // background of error icons and chips
      glass: alpha(tokens.white, 0.96),         // translucent bars that content scrolls under
      navy: tokens.navy,
    },
    // Text and fills on a navy background (auth panel, admin sidebar, welcome card)
    onNavy: {
      primary: tokens.white,
      secondary: alpha(tokens.white, 0.76),
      muted: alpha(tokens.white, 0.56),
      hover: alpha(tokens.white, 0.08),
      selected: alpha(tokens.white, 0.13),
      divider: alpha(tokens.white, 0.14),
    },
    // Dark veil over photos: "+4" tile, viewer arrows and counter
    overlay: { main: 'rgba(0, 0, 0, 0.5)', strong: 'rgba(0, 0, 0, 0.7)' },
    brand: { tealDeep: tokens.tealDeep },
    action: {
      active: tokens.gray,
      hover: alpha(tokens.navy, 0.05),
      selected: alpha(tokens.teal, 0.12),
      focus: alpha(tokens.teal, 0.16),
      disabledBackground: alpha(tokens.navy, 0.08),
    },
  },

  // Keep Material's 4px unit: sx={{ borderRadius: 2 }} means 8px, 3 means 12px, 4 means 16px.
  // Component radii (buttons 10, cards 16, dialogs 20...) are set explicitly below.
  shape: { borderRadius: 4 },
  shadows,

  // Cover banners: sx={{ background: (t) => t.gradients.group }}
  gradients: {
    profile: `linear-gradient(115deg, ${tokens.navy} 0%, #2C5A6E 55%, ${tokens.teal} 100%)`,   // people: navy
    group: `linear-gradient(115deg, ${tokens.sage} 0%, #CFE5DC 60%, #B5DAD1 100%)`,           // groups: sage
  },

  typography: {
    fontFamily: FONT,
    // Scale: 28 / 22 / 18 for titles, 15 body, 14 secondary, 13 metadata. Nothing smaller than 12.
    h1: { fontSize: '2.25rem', fontWeight: 800, lineHeight: 1.2, letterSpacing: '-0.02em', color: tokens.navy, textWrap: 'balance' },
    h2: { fontSize: '1.875rem', fontWeight: 800, lineHeight: 1.25, letterSpacing: '-0.02em', color: tokens.navy, textWrap: 'balance' },
    h3: { fontSize: '1.625rem', fontWeight: 700, lineHeight: 1.3, letterSpacing: '-0.015em', color: tokens.navy, textWrap: 'balance' },
    h4: { fontSize: '1.75rem', fontWeight: 700, lineHeight: 1.25, letterSpacing: '-0.015em', color: tokens.navy, textWrap: 'balance' },
    h5: { fontSize: '1.375rem', fontWeight: 700, lineHeight: 1.3, letterSpacing: '-0.01em', color: tokens.navy, textWrap: 'balance' },
    h6: { fontSize: '1.125rem', fontWeight: 700, lineHeight: 1.4, letterSpacing: '-0.005em', color: tokens.navy, textWrap: 'balance' },
    subtitle1: { fontSize: '1rem', fontWeight: 600, lineHeight: 1.45, color: tokens.navy },
    subtitle2: { fontSize: '0.875rem', fontWeight: 600, lineHeight: 1.45, color: tokens.navy },
    body1: { fontSize: '0.9375rem', lineHeight: 1.6, textWrap: 'pretty' },
    body2: { fontSize: '0.875rem', lineHeight: 1.55, textWrap: 'pretty' },
    caption: { fontSize: '0.8125rem', lineHeight: 1.45 },
    overline: { fontSize: '0.75rem', fontWeight: 700, letterSpacing: '0.08em', lineHeight: 1.6 },
    button: { fontSize: '0.875rem', fontWeight: 600, textTransform: 'none', letterSpacing: 0 },
  },

  components: {
    MuiCssBaseline: {
      styleOverrides: {
        ':root': {
          // ≥ 4.5:1 against both cream (#FAF8F3) and white (#FFFFFF) for WCAG 1.4.11 non-text contrast
          '--scrollbar-thumb': tokens.gray,
          '--scrollbar-track': 'transparent',
        },
        html: {
          colorScheme: 'light',
          accentColor: tokens.tealDark,
          fontSizeAdjust: 'from-font',
          WebkitFontSmoothing: 'antialiased',
          MozOsxFontSmoothing: 'grayscale',
          scrollbarGutter: 'stable',
          scrollbarColor: 'var(--scrollbar-thumb) var(--scrollbar-track)',
        },
        body: { backgroundColor: tokens.cream, overflowX: 'clip' },
        '::selection': { backgroundColor: alpha(tokens.teal, 0.22) },
        // Lucide icons: one stroke weight everywhere, and never squashed inside flex rows
        '.lucide': { strokeWidth: 1.75, flexShrink: 0 },
        'a:focus-visible': { ...focusRing, borderRadius: 4 },
        '.visually-hidden:where(:not(:focus-within, :active))': {
          position: 'absolute !important',
          clipPath: 'inset(50%) !important',
          overflow: 'hidden !important',
          width: '1px !important',
          height: '1px !important',
          margin: '-1px !important',
          padding: '0 !important',
          border: '0 !important',
          whiteSpace: 'nowrap !important',
        },
        '.skip-link:focus-visible': {
          position: 'fixed',
          top: 12,
          left: 12,
          zIndex: 2000,
          padding: '10px 16px',
          borderRadius: 10,
          backgroundColor: tokens.navy,
          color: tokens.white,
          fontWeight: 600,
          fontSize: '0.875rem',
          textDecoration: 'none',
          ...focusRing,
        },
        '@media (prefers-contrast: more)': {
          ':root': {
            '--scrollbar-thumb': '#0F172A',
            '--scrollbar-track': tokens.white,
          },
        },
        '@supports not (scrollbar-color: auto)': {
          'html::-webkit-scrollbar': { width: 12, height: 12 },
          'html::-webkit-scrollbar-thumb': { background: 'var(--scrollbar-thumb)', borderRadius: 6 },
          'html::-webkit-scrollbar-track': { background: 'var(--scrollbar-track)' },
        },
      },
    },

    // ---------- surfaces ----------
    MuiPaper: {
      styleOverrides: {
        root: { backgroundImage: 'none' },
        outlined: { borderColor: tokens.border, borderRadius: 12 },
        // The app's "card" surface (Paper and Card default to elevation 1): hairline border, barely-there shadow
        elevation1: { boxShadow: SHADOW.xs, border: `1px solid ${tokens.border}`, borderRadius: 16 },
      },
    },
    MuiCard: { styleOverrides: { root: { borderRadius: 16 } } },
    MuiCardHeader: {
      styleOverrides: {
        root: { padding: '16px 16px 12px' },
        title: { fontSize: '0.9375rem', fontWeight: 600, lineHeight: 1.4, color: tokens.navy },
        subheader: { fontSize: '0.8125rem', lineHeight: 1.45, color: tokens.gray },
        action: { margin: 0, alignSelf: 'center' },
      },
    },
    MuiAppBar: {
      defaultProps: { elevation: 0, color: 'inherit' },
      styleOverrides: {
        root: {
          backgroundColor: alpha(tokens.white, 0.92),
          backdropFilter: 'saturate(180%) blur(12px)',
          borderBottom: `1px solid ${tokens.border}`,
          color: tokens.navy,
        },
      },
    },
    MuiDivider: { styleOverrides: { root: { borderColor: tokens.border } } },

    // ---------- buttons ----------
    MuiButtonBase: {
      defaultProps: { disableRipple: true },
      styleOverrides: { root: { '&.Mui-focusVisible': focusRing } },
    },
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: {
        root: {
          borderRadius: 10,
          padding: '8px 16px',
          lineHeight: 1.5,
          transition: `background-color ${EASE}, border-color ${EASE}, color ${EASE}, transform ${EASE}`,
          '@media (prefers-reduced-motion: no-preference)': {
            '&:active': { transform: 'translateY(0.5px)' },
          },
          variants: [
            {
              props: { variant: 'contained', color: 'primary' },
              style: { backgroundColor: tokens.tealDark, '&:hover': { backgroundColor: tokens.tealDeep } },
            },
            {
              props: { variant: 'outlined', color: 'primary' },
              style: {
                color: tokens.navy, borderColor: tokens.border, backgroundColor: tokens.white,
                '&:hover': { borderColor: '#CBD5E1', backgroundColor: alpha(tokens.navy, 0.04) },
              },
            },
            {
              props: { variant: 'text', color: 'primary' },
              style: { color: tokens.tealDark, '&:hover': { backgroundColor: alpha(tokens.teal, 0.1) } },
            },
            {
              props: { variant: 'outlined', color: 'error' },
              style: { borderColor: alpha('#C8463C', 0.4) },
            },
          ],
        },
        sizeSmall: { padding: '5px 12px', fontSize: '0.8125rem', borderRadius: 8 },
        sizeLarge: { padding: '11px 22px', fontSize: '0.9375rem' },
        startIcon: { marginRight: 6 },
      },
    },
    MuiIconButton: {
      styleOverrides: {
        root: {
          borderRadius: 10,
          transition: `background-color ${EASE}, color ${EASE}`,
          '&:hover': { backgroundColor: alpha(tokens.navy, 0.06) },
        },
      },
    },
    MuiToggleButton: {
      styleOverrides: {
        root: {
          borderRadius: 10,
          textTransform: 'none', fontWeight: 600, borderColor: tokens.border, color: tokens.gray,
          '&.Mui-selected': { backgroundColor: tokens.sage, color: tokens.navy },
          '&.Mui-selected:hover': { backgroundColor: SAGE_HOVER },
        },
      },
    },

    // ---------- inputs ----------
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: 10,
          backgroundColor: tokens.white,
          transition: `box-shadow ${EASE}`,
          '& .MuiOutlinedInput-notchedOutline': { borderColor: tokens.border, transition: `border-color ${EASE}` },
          '&:hover:not(.Mui-disabled):not(.Mui-error) .MuiOutlinedInput-notchedOutline': { borderColor: '#B8C4D2' },
          '&.Mui-focused:not(.Mui-error)': {
            boxShadow: `0 0 0 3px ${alpha(tokens.teal, 0.16)}`,
            '@media (forced-colors: active)': { outline: '2px solid Highlight', outlineOffset: 2 },
          },
          '&.Mui-focused:not(.Mui-error) .MuiOutlinedInput-notchedOutline': { borderColor: tokens.teal, borderWidth: 1.5 },
          '&.Mui-disabled': { backgroundColor: '#F8FAFC' },
        },
        input: { '&::placeholder': { color: '#94A3B8', opacity: 1 } },
      },
    },
    MuiInputLabel: {
      styleOverrides: { root: { color: tokens.gray, '&.Mui-focused:not(.Mui-error)': { color: tokens.tealDark } } },
    },
    MuiFormHelperText: { styleOverrides: { root: { marginLeft: 2, fontSize: '0.8125rem' } } },
    MuiFormControlLabel: { styleOverrides: { label: { fontSize: '0.9375rem' } } },
    MuiCheckbox: { styleOverrides: { root: { color: '#94A3B8' } } },
    MuiRadio: { styleOverrides: { root: { color: '#94A3B8' } } },

    // ---------- navigation ----------
    MuiTabs: {
      styleOverrides: {
        root: { minHeight: 46 },
        indicator: { height: 3, borderRadius: '3px 3px 0 0', backgroundColor: tokens.teal },
        scrollButtons: { '&.Mui-disabled': { opacity: 0.3 } },
      },
    },
    MuiTab: {
      styleOverrides: {
        root: {
          minHeight: 46, minWidth: 0, padding: '10px 16px',
          textTransform: 'none', fontWeight: 600, fontSize: '0.9rem', color: tokens.gray,
          transition: `color ${EASE}`,
          '&:hover': { color: tokens.navy },
          '&.Mui-selected': { color: tokens.navy },
        },
      },
    },
    MuiListItemButton: {
      styleOverrides: {
        root: {
          transition: `background-color ${EASE}`,
          '&.Mui-selected': { backgroundColor: tokens.sage },
          '&.Mui-selected:hover': { backgroundColor: SAGE_HOVER },
        },
      },
    },
    MuiListSubheader: {
      styleOverrides: {
        root: {
          fontSize: '0.75rem', fontWeight: 700, letterSpacing: '0.06em', textTransform: 'uppercase',
          color: tokens.gray, lineHeight: '36px', backgroundColor: 'transparent',
        },
      },
    },
    MuiBottomNavigation: { styleOverrides: { root: { minHeight: 60, height: 'auto', backgroundColor: 'transparent' } } },
    MuiBottomNavigationAction: {
      styleOverrides: {
        root: {
          minWidth: 0, padding: '6px 0', color: tokens.gray, gap: 2,
          '&.Mui-selected': { color: tokens.tealDark },
        },
        label: { fontSize: '0.75rem', fontWeight: 600, '&.Mui-selected': { fontSize: '0.75rem' } },
      },
    },
    MuiLink: {
      defaultProps: { underline: 'hover' },
      styleOverrides: {
        root: {
          textDecorationColor: 'currentColor',
          variants: [{ props: { color: 'primary' }, style: { color: tokens.tealDark, fontWeight: 500 } }],
        },
      },
    },

    // ---------- overlays ----------
    MuiMenu: {
      styleOverrides: {
        paper: { borderRadius: 12, border: `1px solid ${tokens.border}`, boxShadow: SHADOW.md, marginTop: 6 },
        list: { padding: 6 },
      },
    },
    MuiMenuItem: {
      styleOverrides: {
        root: {
          borderRadius: 8, minHeight: 38, fontSize: '0.9rem', gap: 10,
          '&.Mui-selected': { backgroundColor: tokens.sage },
          '&.Mui-selected:hover': { backgroundColor: SAGE_HOVER },
        },
      },
    },
    MuiPopover: {
      styleOverrides: { paper: { borderRadius: 12, border: `1px solid ${tokens.border}`, boxShadow: SHADOW.md } },
    },
    MuiAutocomplete: {
      styleOverrides: {
        paper: { borderRadius: 12, border: `1px solid ${tokens.border}`, boxShadow: SHADOW.md, marginTop: 4 },
        option: { borderRadius: 8, margin: '0 6px', fontSize: '0.9rem' },
      },
    },
    MuiDialog: {
      styleOverrides: {
        paper: { borderRadius: 20, boxShadow: SHADOW.lg, border: 'none', overscrollBehavior: 'contain' },
        // Phones: dialogs use nearly the whole width instead of leaving 32px margins
        paperFullWidth: { '@media (max-width: 599.95px)': { margin: 12, width: 'calc(100% - 24px)' } },
      },
    },
    MuiBackdrop: {
      styleOverrides: {
        root: { variants: [{ props: { invisible: false }, style: { backgroundColor: alpha(tokens.navy, 0.45) } }] },
      },
    },
    MuiDialogTitle: {
      styleOverrides: { root: { fontSize: '1.125rem', fontWeight: 700, color: tokens.navy, padding: '20px 24px 12px' } },
    },
    MuiDialogContent: { styleOverrides: { root: { fontSize: '0.9375rem' } } },
    MuiDialogActions: { styleOverrides: { root: { padding: '12px 24px 20px', gap: 4 } } },
    MuiTooltip: {
      defaultProps: { arrow: true, enterDelay: 300 },
      styleOverrides: {
        tooltip: { backgroundColor: tokens.navy, fontSize: '0.75rem', fontWeight: 500, borderRadius: 8, padding: '6px 10px' },
        arrow: { color: tokens.navy },
      },
    },

    // ---------- data display ----------
    MuiAvatar: {
      styleOverrides: {
        // Initials avatars: sage disc with navy letter, instead of Material grey
        colorDefault: { backgroundColor: tokens.sage, color: tokens.navy, fontWeight: 700 },
        root: { fontSize: '1rem' },
        rounded: { borderRadius: 12 },
      },
    },
    MuiBadge: {
      styleOverrides: {
        badge: { fontWeight: 700, fontSize: '0.6875rem', minWidth: 18, minHeight: 18, height: 'auto', padding: '0 5px' },
        colorError: {
          backgroundColor: BADGE_RED,
          boxShadow: `0 0 0 2px ${tokens.white}`,
          '@media (forced-colors: active)': { border: '1px solid CanvasText' },
        },
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          borderRadius: 8, fontWeight: 500, fontSize: '0.8125rem',
          variants: [
            { props: { variant: 'filled', color: 'default' }, style: { backgroundColor: tokens.sage, color: tokens.navy } },
            { props: { variant: 'outlined', color: 'default' }, style: { borderColor: tokens.border, color: tokens.charcoal } },
            // Coloured chips are soft tints: status labels, not buttons
            { props: { variant: 'filled', color: 'primary' }, style: { backgroundColor: alpha(tokens.teal, 0.14), color: tokens.tealDeep } },
            { props: { variant: 'filled', color: 'warning' }, style: { backgroundColor: '#FDF1DC', color: '#8A5208' } },
            { props: { variant: 'filled', color: 'error' }, style: { backgroundColor: ERROR_SOFT, color: '#A2352C' } },
            { props: { variant: 'filled', color: 'success' }, style: { backgroundColor: '#E0F2E8', color: '#1F6B42' } },
          ],
        },
        sizeSmall: { minHeight: 24, height: 'auto' },
        labelSmall: { paddingLeft: 8, paddingRight: 8 },
      },
    },
    MuiAlert: {
      styleOverrides: {
        root: {
          borderRadius: 12, fontSize: '0.875rem', alignItems: 'center',
          variants: [
            { props: { variant: 'standard', severity: 'info' }, style: { backgroundColor: tokens.sage, color: tokens.navy, '& .MuiAlert-icon': { color: tokens.tealDark } } },
            { props: { variant: 'standard', severity: 'success' }, style: { backgroundColor: '#E0F2E8', color: '#1B5E3A' } },
            { props: { variant: 'standard', severity: 'warning' }, style: { backgroundColor: '#FDF1DC', color: '#7A4A0A' } },
            { props: { variant: 'standard', severity: 'error' }, style: { backgroundColor: ERROR_SOFT, color: '#8F2E26' } },
          ],
        },
      },
    },
    MuiTableCell: {
      styleOverrides: {
        root: { borderColor: tokens.border, fontSize: '0.875rem' },
        head: {
          fontSize: '0.75rem', fontWeight: 700, letterSpacing: '0.04em', textTransform: 'uppercase',
          color: tokens.gray, backgroundColor: '#F8FAFC', whiteSpace: 'nowrap', textWrap: 'balance',
        },
      },
    },
    MuiTableRow: {
      styleOverrides: { root: { '&:last-child td': { borderBottom: 0 }, '&.MuiTableRow-hover:hover': { backgroundColor: alpha(tokens.navy, 0.03) } } },
    },
    MuiCircularProgress: {
      styleOverrides: {
        root: { '@media (prefers-reduced-motion: reduce)': { animationDuration: '6s' } },
        circle: { '@media (prefers-reduced-motion: reduce)': { animation: 'none', strokeDasharray: '60px, 200px' } },
      },
    },
    MuiLinearProgress: { styleOverrides: { root: { borderRadius: 4, height: 6, backgroundColor: tokens.sage } } },
    MuiSkeleton: {
      defaultProps: { animation: 'wave' },
      styleOverrides: {
        root: {
          backgroundColor: alpha(tokens.navy, 0.07),
          '@media (prefers-reduced-motion: reduce)': { '&::after': { animation: 'none' } },
        },
        rounded: { borderRadius: 10 },
      },
    },
    MuiPaginationItem: {
      styleOverrides: { root: { fontWeight: 600, '&.Mui-selected': { backgroundColor: tokens.sage, color: tokens.navy } } },
    },
  },
});

export default theme;
