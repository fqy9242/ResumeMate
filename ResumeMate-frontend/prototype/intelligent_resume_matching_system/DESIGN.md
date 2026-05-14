---
name: Intelligent Resume & Matching System
colors:
  surface: '#f7f9fb'
  surface-dim: '#d8dadc'
  surface-bright: '#f7f9fb'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f2f4f6'
  surface-container: '#eceef0'
  surface-container-high: '#e6e8ea'
  surface-container-highest: '#e0e3e5'
  on-surface: '#191c1e'
  on-surface-variant: '#424656'
  inverse-surface: '#2d3133'
  inverse-on-surface: '#eff1f3'
  outline: '#727687'
  outline-variant: '#c2c6d8'
  surface-tint: '#0054d6'
  primary: '#0050cb'
  on-primary: '#ffffff'
  primary-container: '#0066ff'
  on-primary-container: '#f8f7ff'
  inverse-primary: '#b3c5ff'
  secondary: '#00677f'
  on-secondary: '#ffffff'
  secondary-container: '#00ccf9'
  on-secondary-container: '#005266'
  tertiary: '#a33200'
  on-tertiary: '#ffffff'
  tertiary-container: '#cc4204'
  on-tertiary-container: '#fff6f4'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#dae1ff'
  primary-fixed-dim: '#b3c5ff'
  on-primary-fixed: '#001849'
  on-primary-fixed-variant: '#003fa4'
  secondary-fixed: '#b7eaff'
  secondary-fixed-dim: '#4cd6ff'
  on-secondary-fixed: '#001f28'
  on-secondary-fixed-variant: '#004e60'
  tertiary-fixed: '#ffdbd0'
  tertiary-fixed-dim: '#ffb59d'
  on-tertiary-fixed: '#390c00'
  on-tertiary-fixed-variant: '#832600'
  background: '#f7f9fb'
  on-background: '#191c1e'
  surface-variant: '#e0e3e5'
typography:
  display-lg:
    fontFamily: Inter, PingFang SC
    fontSize: 48px
    fontWeight: '700'
    lineHeight: '1.2'
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Inter, PingFang SC
    fontSize: 32px
    fontWeight: '600'
    lineHeight: '1.3'
  headline-md:
    fontFamily: Inter, PingFang SC
    fontSize: 24px
    fontWeight: '600'
    lineHeight: '1.4'
  body-lg:
    fontFamily: Inter, PingFang SC
    fontSize: 18px
    fontWeight: '400'
    lineHeight: '1.6'
  body-md:
    fontFamily: Inter, PingFang SC
    fontSize: 16px
    fontWeight: '400'
    lineHeight: '1.6'
  label-sm:
    fontFamily: Inter, PingFang SC
    fontSize: 14px
    fontWeight: '500'
    lineHeight: '1.4'
    letterSpacing: 0.01em
  headline-lg-mobile:
    fontFamily: Inter, PingFang SC
    fontSize: 28px
    fontWeight: '600'
    lineHeight: '1.3'
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  unit: 4px
  container-max: 1280px
  gutter: 24px
  margin-mobile: 16px
  margin-desktop: 40px
  stack-sm: 8px
  stack-md: 16px
  stack-lg: 32px
---

## Brand & Style
The design system is engineered for a high-performance AI career tool that balances authority with accessibility. The target audience—university students and job seekers—requires an interface that feels both cutting-edge and deeply trustworthy. 

The aesthetic identity is a fusion of **Corporate Modern** and **Glassmorphism**. It utilizes expansive white space to reduce cognitive load during the stressful job application process, while technical sophistication is signaled through translucent layers and precision-engineered UI elements. The "AI-forward" nature is expressed through subtle gradients and light-refractive properties rather than heavy decoration, ensuring the focus remains on the user's data and career outcomes.

## Colors
The palette is anchored by "Tech Blue" (#0066FF), a color that denotes intelligence and professional reliability. 
- **Primary:** Used for actionable elements, progress indicators, and key AI highlights.
- **Secondary:** A lighter cyan used for accents and within gradients to simulate "energy" in AI processing states.
- **Neutrals:** A range of cool grays (Slate) provides the structural foundation. Surfaces utilize a "Clean White" (#FFFFFF) base, while the background shifts to a very soft "Off-White" (#F8FAFC) to create subtle contrast.
- **Semantic Colors:** Success (Emerald), Warning (Amber), and Error (Rose) follow industry standards but are slightly desaturated to maintain the professional tone.

## Typography
The typographic system prioritizes legibility and hierarchy across bilingual content (Chinese and English). 
- **Font Stack:** Inter is preferred for alphanumeric characters and UI labels, while PingFang SC provides the primary rendering for Mandarin text.
- **Hierarchy:** Display and Headline levels use a bold weight (600-700) to anchor the page. Body text is kept at a comfortable 16px (md) or 18px (lg) to ensure long-form resume content is easy to scan.
- **Contextual Usage:** Label styles are used for metadata, tags, and small captions, often in a medium weight to maintain clarity at smaller scales.

## Layout & Spacing
This design system employs a **Fixed Grid** approach for desktop productivity views and a **Fluid Fluid** approach for mobile. 
- **Grid:** A 12-column grid system is used for the main dashboard and resume editor. On desktop, content is centered within a 1280px container.
- **Rhythm:** Spacing follows a 4px baseline. Components like input fields and cards should use `stack-md` (16px) internal padding, while sections should be separated by `stack-lg` (32px).
- **Responsiveness:** On mobile devices, the 12-column grid collapses to a 4-column layout. Horizontal margins are reduced to 16px to maximize screen real estate for text-heavy resume data.

## Elevation & Depth
Depth is created through **Glassmorphism** and **Ambient Shadows** rather than stark borders.
- **Base Layer:** The background is flat and neutral.
- **Surface Layer:** White cards with a very soft, diffused shadow (Blur: 20px, Y: 4px, Color: `rgba(15, 23, 42, 0.05)`).
- **Overlay Layer:** Modals and AI Floating Panels use a backdrop blur (12px) with a semi-transparent white fill (70% opacity) and a 1px inner border (10% white) to simulate the "Glass" effect.
- **Interactive States:** Buttons and cards slightly lift on hover, increasing shadow depth and opacity to indicate interactability.

## Shapes
The shape language is defined by the **Rounded (12px)** standard.
- **Components:** Buttons, Input Fields, and Selection Chips all utilize the 0.5rem (8px) to 0.75rem (12px) radius to soften the technical nature of the tool.
- **Containers:** Large cards and the main resume preview area use the `rounded-xl` (1.5rem / 24px) setting to create a friendly, modern frame for content.
- **Consistency:** Icons should also follow a rounded cap and corner style to match the UI's geometry.

## Components
- **Buttons:** Primary buttons use the `accent_gradient` with white text. Secondary buttons use a subtle gray fill or a transparent ghost style with a 1px blue border.
- **Cards:** Used for job listings and resume sections. Features a 12px corner radius, a subtle shadow, and a 1px border (`#E2E8F0`).
- **Input Fields:** Minimalist design with a focus on the focus state. When active, the border shifts to Primary Blue with a soft 4px glow (outer shadow).
- **AI Matching Chips:** Use a glassmorphic background (translucent blue) with high-contrast text to indicate match percentages or AI-extracted skills.
- **Progress Steppers:** Vertical and horizontal steppers use a clean line-and-node style, with completed steps utilizing the Primary Blue color and a check icon.
- **Status Indicators:** Pulsing "AI Analyzing" states use a soft secondary blue glow to indicate background processing without being intrusive.