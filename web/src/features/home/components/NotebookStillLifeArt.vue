<template>
  <svg
    class="notebook-art-svg"
    viewBox="0 0 420 220"
    preserveAspectRatio="xMidYMid slice"
    aria-hidden="true"
  >
    <defs>
      <radialGradient id="nb-amber-glow" cx="56%" cy="46%" r="54%">
        <stop offset="0%" stop-color="#eab05e" stop-opacity="0.38" />
        <stop offset="52%" stop-color="#9e6d36" stop-opacity="0.14" />
        <stop offset="100%" stop-color="#0d201d" stop-opacity="0" />
      </radialGradient>

      <linearGradient id="nb-page-left" x1="0" y1="0" x2="1" y2="0.15">
        <stop offset="0%" stop-color="#efe3cc" />
        <stop offset="82%" stop-color="#f7eedc" />
        <stop offset="100%" stop-color="#d8c7ab" />
      </linearGradient>

      <linearGradient id="nb-page-right" x1="0" y1="0.1" x2="1" y2="0">
        <stop offset="0%" stop-color="#d9c8ac" />
        <stop offset="16%" stop-color="#f8efe0" />
        <stop offset="100%" stop-color="#eadbc2" />
      </linearGradient>

      <linearGradient id="nb-pencil-wood" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="#e5aa5d" />
        <stop offset="50%" stop-color="#c6853c" />
        <stop offset="100%" stop-color="#8d5822" />
      </linearGradient>

      <filter id="nb-drop" x="-25%" y="-25%" width="150%" height="150%">
        <feDropShadow dx="0" dy="12" stdDeviation="11" flood-color="#040c0a" flood-opacity="0.62" />
      </filter>
    </defs>

    <!-- Ambient Warm Glow & Stardust -->
    <rect width="420" height="220" fill="url(#nb-amber-glow)" />

    <g fill="#fbd794">
      <circle cx="76" cy="48" r="1.4" opacity="0.55" />
      <circle cx="112" cy="84" r="1.1" opacity="0.4" />
      <circle cx="138" cy="34" r="1.6" opacity="0.65" />
      <circle cx="298" cy="32" r="1.5" opacity="0.7" />
      <circle cx="348" cy="54" r="2" opacity="0.6" />
      <circle cx="372" cy="96" r="1.3" opacity="0.5" />
      <circle cx="328" cy="134" r="1.6" opacity="0.55" />
      <circle cx="92" cy="132" r="1.2" opacity="0.45" />
    </g>

    <!-- Botanical Olive Sprigs peeking behind notebook right side -->
    <g class="nb-leaves" transform="translate(278, 86)">
      <path d="M 0 36 C 24 22 48 6 68 -14" stroke="#5b7f62" stroke-width="2" fill="none" />
      <ellipse cx="32" cy="8" rx="13" ry="5.5" transform="rotate(-38 32 8)" fill="#588062" />
      <ellipse cx="52" cy="-4" rx="12" ry="5" transform="rotate(-26 52 -4)" fill="#6d9874" />
      <ellipse cx="46" cy="16" rx="13" ry="5.5" transform="rotate(-6 46 16)" fill="#4c7256" />
      <ellipse cx="64" cy="2" rx="11" ry="4.5" transform="rotate(-14 64 2)" fill="#7ba680" />
    </g>

    <!-- Open Tactile Cream Notebook (Perspective Flat-lay) -->
    <g class="nb-book" filter="url(#nb-drop)" transform="translate(206, 94)">
      <!-- Dark Leather Cover Base -->
      <path
        d="M -92 -42 L -2 -34 L 90 -46 L 102 44 L 2 56 L -104 42 Z"
        fill="#2c3e37"
        stroke="#627b6e"
        stroke-width="1"
      />
      <!-- Page Stack Thickness Edge -->
      <path
        d="M -98 37 L 0 49 L 96 38 L 98 43 L 0 55 L -100 42 Z"
        fill="#cbb99d"
      />

      <!-- Left Cream Page -->
      <path
        d="M -88 -45 C -56 -48 -24 -44 0 -36 L 0 47 C -28 39 -60 36 -96 38 Z"
        fill="url(#nb-page-left)"
      />
      <!-- Right Cream Page -->
      <path
        d="M 0 -36 C 24 -45 56 -50 86 -48 L 94 36 C 62 35 28 39 0 47 Z"
        fill="url(#nb-page-right)"
      />
      <!-- Center Spine Crease -->
      <line x1="0" y1="-36" x2="0" y2="47" stroke="#b5a285" stroke-width="1.4" />

      <!-- Subtle Ruled Lines on Left & Right Pages -->
      <g stroke="#cbbba1" stroke-width="1" stroke-linecap="round" opacity="0.72">
        <line x1="-76" y1="-26" x2="-14" y2="-21" />
        <line x1="-78" y1="-13" x2="-14" y2="-8" />
        <line x1="-80" y1="0" x2="-14" y2="5" />
        <line x1="-82" y1="13" x2="-14" y2="18" />
        <line x1="-84" y1="26" x2="-26" y2="30" />

        <line x1="14" y1="-22" x2="74" y2="-28" />
        <line x1="14" y1="-9" x2="76" y2="-15" />
        <line x1="14" y1="4" x2="78" y2="-2" />
        <line x1="14" y1="17" x2="80" y2="11" />
        <line x1="14" y1="30" x2="64" y2="25" />
      </g>

      <!-- Soft Pencil Cast Shadow -->
      <path d="M 28 28 L 88 -26 L 93 -22 L 32 31 Z" fill="#8b785d" opacity="0.32" />

      <!-- Warm Cedar Wooden Pencil Resting on Right Page -->
      <g class="nb-pencil" transform="translate(56, 0) rotate(-42)">
        <rect x="-3" y="-44" width="6.5" height="68" rx="1.5" fill="url(#nb-pencil-wood)" />
        <!-- Gold ferrule & eraser -->
        <rect x="-3" y="-50" width="6.5" height="6" fill="#d9b46e" />
        <rect x="-3" y="-55" width="6.5" height="5" rx="1.5" fill="#d97f76" />
        <!-- Sharpened wood cone & graphite tip -->
        <polygon points="-3,24 3.5,24 0.25,35" fill="#efd2a9" />
        <polygon points="-1,31 1.5,31 0.25,35.5" fill="#363b38" />
      </g>
    </g>
  </svg>
</template>

<style scoped>
.notebook-art-svg {
  display: block;
  width: 100%;
  height: 100%;
}
</style>
