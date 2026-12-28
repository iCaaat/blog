<script setup>
import { computed } from 'vue'

const props = defineProps({
  theme: {
    type: String,
    default: 'paper', // 'paper' | 'christmas' | 'manual' | 'magazine'
  },
})

const isFestive = computed(() => props.theme === 'christmas')
</script>

<template>
  <div class="theme-scene-host" aria-hidden="true">
    <Transition name="scene-fade" mode="out-in">
      <!-- ======================== 1. MANUAL: ORBITAL ASTROLABE & DIGITAL TOPOGRAPHY ======================== -->
      <svg
        v-if="theme === 'manual'"
        key="manual"
        class="valley-art-svg"
        viewBox="0 0 920 520"
        preserveAspectRatio="xMidYMid slice"
      >
        <defs>
          <linearGradient id="m-sky" x1="0.1" y1="0" x2="0.88" y2="1">
            <stop offset="0%" stop-color="#050e1a" />
            <stop offset="46%" stop-color="#0b2038" />
            <stop offset="85%" stop-color="#133859" />
            <stop offset="100%" stop-color="#1b4d70" />
          </linearGradient>
          <radialGradient id="m-planet-glow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stop-color="#8de6ff" stop-opacity="0.88" />
            <stop offset="28%" stop-color="#4db6f5" stop-opacity="0.38" />
            <stop offset="68%" stop-color="#1d65b8" stop-opacity="0.14" />
            <stop offset="100%" stop-color="#1d65b8" stop-opacity="0" />
          </radialGradient>
          <linearGradient id="m-ridge-1" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" stop-color="#215482" stop-opacity="0.72" />
            <stop offset="100%" stop-color="#0a1c30" stop-opacity="0.92" />
          </linearGradient>
          <linearGradient id="m-ridge-2" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" stop-color="#163c62" stop-opacity="0.86" />
            <stop offset="100%" stop-color="#071322" stop-opacity="0.96" />
          </linearGradient>
          <linearGradient id="m-data-stream" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" stop-color="#a8f0ff" stop-opacity="0.95" />
            <stop offset="45%" stop-color="#4cc2f0" stop-opacity="0.75" />
            <stop offset="100%" stop-color="#194b7d" stop-opacity="0.35" />
          </linearGradient>
          <linearGradient id="m-left-scrim" x1="0" y1="0.3" x2="0.72" y2="0.55">
            <stop offset="0%" stop-color="#040c16" stop-opacity="0.8" />
            <stop offset="56%" stop-color="#061221" stop-opacity="0.35" />
            <stop offset="100%" stop-color="#061221" stop-opacity="0" />
          </linearGradient>
        </defs>

        <rect width="920" height="520" fill="url(#m-sky)" />

        <!-- Precision Coordinate Meridian Grid -->
        <g stroke="#64b8f2" stroke-width="0.75" opacity="0.14" fill="none">
          <line x1="0" y1="104" x2="920" y2="104" />
          <line x1="0" y1="208" x2="920" y2="208" />
          <line x1="0" y1="312" x2="920" y2="312" />
          <line x1="0" y1="416" x2="920" y2="416" />
          <line x1="230" y1="0" x2="230" y2="520" />
          <line x1="460" y1="0" x2="460" y2="520" />
          <line x1="690" y1="0" x2="690" y2="520" />
          <circle cx="642" cy="204" r="196" stroke-dasharray="4 7" opacity="0.7" />
        </g>

        <!-- Deep Space Stars -->
        <g fill="#d8f3ff" opacity="0.72">
          <circle cx="164" cy="56" r="1.2" />
          <circle cx="294" cy="44" r="1.4" />
          <circle cx="408" cy="76" r="1.1" />
          <circle cx="512" cy="38" r="1.6" />
          <circle cx="764" cy="52" r="1.3" />
          <circle cx="848" cy="86" r="1.5" />
          <circle cx="792" cy="142" r="1.2" />
          <circle cx="484" cy="148" r="1.1" />
        </g>

        <!-- Glowing Orbital Astrolabe & Planet Core -->
        <g transform="translate(642, 204)">
          <circle cx="0" cy="0" r="188" fill="url(#m-planet-glow)" />
          <!-- Tilted Orbital Rings -->
          <ellipse cx="0" cy="0" rx="164" ry="44" transform="rotate(-18)" fill="none" stroke="#85d7ff" stroke-width="1.4" opacity="0.55" />
          <ellipse cx="0" cy="0" rx="122" ry="32" transform="rotate(14)" fill="none" stroke="#5ce0ea" stroke-width="1.2" stroke-dasharray="6 5" opacity="0.65" />
          <circle cx="0" cy="0" r="76" fill="none" stroke="#70beff" stroke-width="1" opacity="0.34" />
          <!-- Orbital Beacon Satellites -->
          <circle cx="-136" cy="36" r="4.5" fill="#9cf0ff" />
          <circle cx="144" cy="-38" r="3.5" fill="#77bfff" />
          <circle cx="86" cy="48" r="4" fill="#63e4ef" />
          <!-- Luminous Core -->
          <circle cx="0" cy="0" r="34" fill="#0d2b49" stroke="#8be0ff" stroke-width="1.6" />
          <circle cx="0" cy="0" r="24" fill="#74d4ff" opacity="0.24" />
          <circle cx="0" cy="0" r="11" fill="#d9f7ff" />
        </g>

        <!-- Digital Topographic Wireframe Ridges -->
        <path
          d="M 110 318 L 248 252 L 386 286 L 518 228 L 636 266 L 758 216 L 866 248 L 932 212 L 932 390 L 110 390 Z"
          fill="url(#m-ridge-1)"
          stroke="#67c7ff"
          stroke-opacity="0.38"
          stroke-width="1.3"
        />
        <path
          d="M -20 356 L 142 274 L 304 316 L 474 268 L 584 314 L 724 264 L 842 296 L 936 254 L 936 526 L -20 526 Z"
          fill="url(#m-ridge-2)"
          stroke="#57d8ea"
          stroke-opacity="0.46"
          stroke-width="1.4"
        />

        <!-- Glowing Data Stream Canyon -->
        <path
          d="M 632 296 C 602 314 552 332 572 356 C 594 382 678 394 654 432 C 632 468 532 486 588 524 L 692 524 C 640 484 714 456 710 416 C 706 378 622 368 624 340 C 626 318 652 308 666 296 Z"
          fill="url(#m-data-stream)"
          opacity="0.72"
        />
        <!-- Crisp Contour Echo Lines -->
        <g fill="none" stroke="#80d8ff" stroke-width="1" opacity="0.28">
          <path d="M 320 422 Q 490 368 660 402 T 920 368" />
          <path d="M 260 462 Q 460 412 648 446 T 920 414" />
          <path d="M 410 496 Q 570 460 738 486 T 920 462" />
        </g>

        <!-- Foreground Telemetry Spires -->
        <g fill="#061220" stroke="#5ec5f5" stroke-opacity="0.32" stroke-width="1">
          <rect x="782" y="376" width="12" height="148" rx="2" />
          <rect x="812" y="346" width="16" height="178" rx="2" />
          <rect x="846" y="394" width="11" height="130" rx="2" />
          <circle cx="820" cy="340" r="3" fill="#7be8ff" stroke="none" />
        </g>

        <rect width="920" height="520" fill="url(#m-left-scrim)" />
      </svg>

      <!-- ======================== 2. MAGAZINE: TERRACOTTA SUNSET ARCHES & GOLDEN COAST ======================== -->
      <svg
        v-else-if="theme === 'magazine'"
        key="magazine"
        class="valley-art-svg"
        viewBox="0 0 920 520"
        preserveAspectRatio="xMidYMid slice"
      >
        <defs>
          <linearGradient id="g-sky" x1="0.1" y1="0" x2="0.78" y2="0.92">
            <stop offset="0%" stop-color="#1e110d" />
            <stop offset="36%" stop-color="#4b251c" />
            <stop offset="70%" stop-color="#9e4d32" />
            <stop offset="92%" stop-color="#e3944e" />
            <stop offset="100%" stop-color="#fbd792" />
          </linearGradient>
          <radialGradient id="g-sun-halo" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stop-color="#fff0c4" stop-opacity="0.92" />
            <stop offset="28%" stop-color="#f7b665" stop-opacity="0.54" />
            <stop offset="68%" stop-color="#cc6a3c" stop-opacity="0.18" />
            <stop offset="100%" stop-color="#cc6a3c" stop-opacity="0" />
          </radialGradient>
          <linearGradient id="g-sea" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" stop-color="#d88547" />
            <stop offset="45%" stop-color="#6c3626" />
            <stop offset="100%" stop-color="#22120e" />
          </linearGradient>
          <linearGradient id="g-arch-front" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#6b3424" />
            <stop offset="100%" stop-color="#2a140f" />
          </linearGradient>
          <linearGradient id="g-left-scrim" x1="0" y1="0.3" x2="0.72" y2="0.55">
            <stop offset="0%" stop-color="#140b08" stop-opacity="0.82" />
            <stop offset="56%" stop-color="#1e100c" stop-opacity="0.36" />
            <stop offset="100%" stop-color="#1e100c" stop-opacity="0" />
          </linearGradient>
        </defs>

        <rect width="920" height="520" fill="url(#g-sky)" />

        <!-- Large Warm Editorial Sunset -->
        <circle cx="614" cy="232" r="240" fill="url(#g-sun-halo)" />
        <circle cx="614" cy="232" r="54" fill="#ffe4a4" />

        <!-- Distant Warm Headland & Mediterranean Horizon -->
        <path d="M 300 318 Q 420 278 528 308 L 548 318 Z" fill="#6b3828" opacity="0.72" />
        <path d="M 690 318 Q 796 270 924 294 L 924 318 Z" fill="#5b2d20" opacity="0.82" />

        <!-- Golden Sea Surface & Horizontal Sunset Reflections -->
        <rect x="0" y="316" width="920" height="204" fill="url(#g-sea)" />
        <g stroke="#ffe2a4" stroke-linecap="round" opacity="0.62">
          <line x1="564" y1="330" x2="664" y2="330" stroke-width="2.2" />
          <line x1="544" y1="346" x2="682" y2="346" stroke-width="2.4" />
          <line x1="528" y1="364" x2="694" y2="364" stroke-width="2.6" />
          <line x1="556" y1="384" x2="668" y2="384" stroke-width="2" />
          <line x1="576" y1="406" x2="646" y2="406" stroke-width="1.8" />
        </g>

        <!-- Modernist Terracotta Colonnade Archways Framing the Right Vista -->
        <g>
          <!-- Distant secondary arch -->
          <path
            fill-rule="evenodd"
            d="M 456 520 L 456 178 A 84 84 0 0 1 624 178 L 624 520 Z M 482 520 L 482 184 A 58 58 0 0 1 598 184 L 598 520 Z"
            fill="#4d2419"
            opacity="0.58"
          />
          <!-- Main foreground architectural arch -->
          <path
            fill-rule="evenodd"
            d="M 656 520 L 656 140 A 104 104 0 0 1 864 140 L 864 520 Z M 690 520 L 690 148 A 70 70 0 0 1 830 148 L 830 520 Z"
            fill="url(#g-arch-front)"
            stroke="#e8a464"
            stroke-opacity="0.32"
            stroke-width="1.4"
          />
          <!-- Warm terrace floor band -->
          <polygon points="400,456 920,424 920,520 340,520" fill="#21110d" opacity="0.88" />
          <line x1="400" y1="456" x2="920" y2="424" stroke="#e4a468" stroke-opacity="0.34" stroke-width="1.2" />
        </g>

        <!-- Palm Frond Silhouette on Far Right -->
        <g fill="#1d0e0a" stroke="#1d0e0a" stroke-linecap="round">
          <path d="M 884 520 Q 868 380 842 290" fill="none" stroke-width="7" />
          <path d="M 842 290 Q 790 264 752 288 Q 796 286 842 290 Z" />
          <path d="M 842 290 Q 786 296 756 330 Q 802 312 842 290 Z" />
          <path d="M 842 290 Q 814 236 786 226 Q 822 254 842 290 Z" />
          <path d="M 842 290 Q 888 242 920 256 Q 880 268 842 290 Z" />
          <path d="M 842 290 Q 896 278 920 314 Q 882 296 842 290 Z" />
        </g>

        <rect width="920" height="520" fill="url(#g-left-scrim)" />
      </svg>

      <!-- ======================== 3 & 4. PAPER (SUNSET VALLEY) / CHRISTMAS (AURORA SNOW VALLEY) ======================== -->
      <svg
        v-else
        :key="isFestive ? 'christmas' : 'paper'"
        class="valley-art-svg"
        viewBox="0 0 920 520"
        preserveAspectRatio="xMidYMid slice"
      >
        <defs>
          <linearGradient id="v-sky" x1="0.15" y1="0" x2="0.72" y2="0.88">
            <stop offset="0%" :stop-color="isFestive ? '#071916' : '#0b2220'" />
            <stop offset="38%" :stop-color="isFestive ? '#11332c' : '#18403c'" />
            <stop offset="72%" :stop-color="isFestive ? '#2c584a' : '#7c7656'" />
            <stop offset="92%" :stop-color="isFestive ? '#b68c56' : '#e5a85f'" />
            <stop offset="100%" :stop-color="isFestive ? '#e6bc79' : '#fad58e'" />
          </linearGradient>

          <radialGradient id="v-sun-glow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stop-color="#fff4c8" stop-opacity="0.92" />
            <stop offset="24%" stop-color="#fbd07c" stop-opacity="0.56" />
            <stop offset="58%" stop-color="#df964d" stop-opacity="0.2" />
            <stop offset="100%" stop-color="#df964d" stop-opacity="0" />
          </radialGradient>

          <linearGradient id="v-aurora" x1="0" y1="0.2" x2="1" y2="0.8">
            <stop offset="0%" stop-color="#3de09c" stop-opacity="0" />
            <stop offset="45%" stop-color="#56e8af" stop-opacity="0.28" />
            <stop offset="75%" stop-color="#f2c46d" stop-opacity="0.18" />
            <stop offset="100%" stop-color="#3de09c" stop-opacity="0" />
          </linearGradient>

          <linearGradient id="v-mtn-1" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" :stop-color="isFestive ? '#4c756c' : '#6c7c68'" />
            <stop offset="100%" :stop-color="isFestive ? '#8da696' : '#cfa36d'" stop-opacity="0.78" />
          </linearGradient>

          <linearGradient id="v-mtn-2" x1="0.5" y1="0" x2="0.5" y2="1">
            <stop offset="0%" :stop-color="isFestive ? '#2d5950' : '#2c5c53'" />
            <stop offset="100%" :stop-color="isFestive ? '#5e8276' : '#858665'" />
          </linearGradient>

          <linearGradient id="v-mtn-3" x1="0.4" y1="0" x2="0.6" y2="1">
            <stop offset="0%" :stop-color="isFestive ? '#1e463e' : '#1d4c45'" />
            <stop offset="100%" :stop-color="isFestive ? '#3d695d' : '#4a7060'" />
          </linearGradient>

          <linearGradient id="v-mtn-4" x1="0.3" y1="0" x2="0.6" y2="1">
            <stop offset="0%" :stop-color="isFestive ? '#14352e' : '#143b35'" />
            <stop offset="100%" :stop-color="isFestive ? '#244d43' : '#29574b'" />
          </linearGradient>

          <linearGradient id="v-river" x1="0.48" y1="0" x2="0.55" y2="1">
            <stop offset="0%" stop-color="#ffe7a8" />
            <stop offset="28%" stop-color="#efb568" />
            <stop offset="64%" stop-color="#4e8375" />
            <stop offset="100%" stop-color="#19443e" />
          </linearGradient>

          <linearGradient id="v-river-sheen" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#173e38" stop-opacity="0.7" />
            <stop offset="48%" stop-color="#ffe8ad" stop-opacity="0.88" />
            <stop offset="100%" stop-color="#163b36" stop-opacity="0.72" />
          </linearGradient>

          <linearGradient id="v-left-scrim" x1="0" y1="0.3" x2="0.72" y2="0.55">
            <stop offset="0%" stop-color="#061513" stop-opacity="0.76" />
            <stop offset="54%" stop-color="#081c19" stop-opacity="0.34" />
            <stop offset="100%" stop-color="#081c19" stop-opacity="0" />
          </linearGradient>

          <linearGradient id="v-bottom-scrim" x1="0" y1="0.55" x2="0" y2="1">
            <stop offset="0%" stop-color="#061412" stop-opacity="0" />
            <stop offset="100%" stop-color="#061412" stop-opacity="0.68" />
          </linearGradient>

          <filter id="v-soft-blur" x="-30%" y="-30%" width="160%" height="160%">
            <feGaussianBlur stdDeviation="14" />
          </filter>
        </defs>

        <rect width="920" height="520" fill="url(#v-sky)" />

        <path
          v-if="isFestive"
          d="M 110 86 C 280 24 460 132 680 62 C 780 32 860 58 920 44 L 920 142 C 760 160 560 98 370 150 C 230 185 150 130 110 86 Z"
          fill="url(#v-aurora)"
          filter="url(#v-soft-blur)"
        />

        <g fill="#fff8e3" opacity="0.75">
          <circle cx="148" cy="54" r="1.2" />
          <circle cx="236" cy="38" r="1.5" />
          <circle cx="312" cy="74" r="1.1" />
          <circle cx="388" cy="42" r="1.6" />
          <circle cx="468" cy="64" r="1.2" />
          <circle cx="534" cy="34" r="1.4" />
          <circle cx="624" cy="48" r="1.3" />
          <circle cx="716" cy="38" r="1.5" />
          <circle cx="808" cy="62" r="1.2" />
          <circle cx="862" cy="40" r="1.1" />
        </g>

        <g>
          <circle cx="634" cy="224" r="240" fill="url(#v-sun-glow)" />
          <path
            d="M 410 162 Q 486 144 556 158 T 714 148 Q 782 142 848 158 L 848 176 Q 710 168 576 176 T 410 162 Z"
            fill="#fcdca2"
            opacity="0.22"
            filter="url(#v-soft-blur)"
          />
          <circle cx="634" cy="226" r="44" fill="#fff2c2" opacity="0.38" filter="url(#v-soft-blur)" />
          <circle cx="634" cy="226" r="32" :fill="isFestive ? '#fff3cf' : '#ffebb0'" />

          <g v-if="!isFestive" stroke="#2a3f38" stroke-width="1.7" fill="none" stroke-linecap="round" opacity="0.72">
            <path d="M 544 144 Q 549 139 554 144 Q 559 139 564 144" />
            <path d="M 568 134 Q 572 130 576 134 Q 580 130 584 134" />
            <path d="M 526 154 Q 530 150 534 154 Q 538 150 542 154" />
          </g>
        </g>

        <g>
          <path
            d="M 180 286 L 312 224 L 408 256 L 508 210 L 586 248 L 634 256 L 692 232 L 788 186 L 872 214 L 936 178 L 936 330 L 180 330 Z"
            fill="url(#v-mtn-1)"
          />
          <path
            d="M -20 296 L 96 232 L 214 266 L 348 182 L 468 246 L 566 274 L 634 282 L 722 246 L 832 194 L 936 226 L 936 370 L -20 370 Z"
            fill="url(#v-mtn-2)"
          />
          <ellipse cx="628" cy="288" rx="250" ry="42" fill="#f9cf88" opacity="0.32" filter="url(#v-soft-blur)" />
          <path
            d="M -20 340 L 138 248 L 272 194 L 412 264 L 548 298 L 598 312 L 470 390 L -20 390 Z"
            fill="url(#v-mtn-3)"
          />
          <path
            d="M 940 336 L 842 228 L 738 272 L 664 304 L 622 316 L 716 392 L 940 392 Z"
            fill="url(#v-mtn-3)"
          />
          <g v-if="isFestive" fill="#e6f4ef" opacity="0.32">
            <polygon points="272,194 316,216 286,222 254,208" />
            <polygon points="348,182 384,202 356,206 334,192" />
            <polygon points="842,228 876,246 848,250 822,238" />
          </g>
        </g>

        <g>
          <path
            d="M -20 420 L 186 296 L 352 332 L 548 352 L 584 366 L 440 480 L -20 480 Z"
            fill="url(#v-mtn-4)"
          />
          <path
            d="M 940 432 L 806 294 L 686 338 L 592 362 L 642 478 L 940 478 Z"
            fill="url(#v-mtn-4)"
          />
          <path
            d="M 622 302 C 602 308, 558 318, 566 332 C 574 346, 654 352, 646 372 C 638 392, 524 402, 542 432 C 562 462, 744 476, 796 526 L 522 526 C 482 482, 434 446, 466 416 C 496 388, 576 382, 574 364 C 572 346, 514 338, 528 322 C 542 308, 596 302, 622 302 Z"
            fill="url(#v-river)"
          />
          <path
            d="M 620 306 C 606 318, 580 326, 592 340 C 604 354, 650 362, 632 384 C 614 406, 546 418, 572 448 C 598 478, 706 494, 748 526 L 616 526 C 572 492, 496 456, 518 424 C 538 396, 602 388, 598 368 C 594 348, 556 338, 570 322 Z"
            fill="url(#v-river-sheen)"
            opacity="0.72"
          />
          <g stroke="#fff2c6" stroke-linecap="round" opacity="0.58">
            <line x1="592" y1="326" x2="622" y2="326" stroke-width="1.4" />
            <line x1="586" y1="356" x2="632" y2="356" stroke-width="1.6" />
            <line x1="552" y1="388" x2="612" y2="388" stroke-width="1.8" />
            <line x1="522" y1="422" x2="596" y2="422" stroke-width="2" />
            <line x1="558" y1="456" x2="652" y2="456" stroke-width="2.2" />
            <line x1="596" y1="488" x2="704" y2="488" stroke-width="2.4" />
          </g>

          <g v-if="isFestive" transform="translate(724, 376)">
            <ellipse cx="26" cy="48" rx="34" ry="8" fill="#ffd984" opacity="0.18" />
            <polygon points="0,24 26,4 52,24" fill="#3a2820" stroke="#e9c88a" stroke-width="1" />
            <rect x="7" y="24" width="38" height="24" rx="2" fill="#23332d" />
            <rect x="15" y="30" width="9" height="10" rx="1" fill="#ffd984" />
            <rect x="28" y="30" width="9" height="10" rx="1" fill="#ffd984" />
            <g transform="translate(72, -16)">
              <polygon points="18,0 0,34 36,34" fill="#184734" />
              <polygon points="18,16 -4,52 40,52" fill="#133b2b" />
              <circle cx="18" cy="-2" r="4" fill="#ffe28a" />
              <circle cx="12" cy="22" r="2.5" fill="#ffd478" />
              <circle cx="24" cy="28" r="2.5" fill="#e85d56" />
              <circle cx="10" cy="42" r="2.8" fill="#ffd478" />
              <circle cx="26" cy="44" r="2.5" fill="#fff3d1" />
            </g>
          </g>
        </g>

        <g>
          <path d="M -24 526 L -24 378 C 86 382, 224 402, 356 446 C 454 478, 536 502, 594 526 Z" fill="#0b2420" />
          <path d="M 718 526 C 768 492, 838 456, 944 442 L 944 526 Z" fill="#0c2622" />
          <g fill="#081b18">
            <g transform="translate(316, 386) scale(0.95)">
              <polygon points="16,0 3,24 29,24" />
              <polygon points="16,12 0,40 32,40" />
              <polygon points="16,26 -3,56 35,56" />
              <rect x="13.5" y="54" width="5" height="14" />
            </g>
            <g transform="translate(352, 376) scale(1.12)">
              <polygon points="16,0 3,24 29,24" />
              <polygon points="16,13 0,40 32,40" />
              <polygon points="16,27 -4,58 36,58" />
              <rect x="13.5" y="56" width="5" height="16" />
            </g>
            <g transform="translate(394, 412) scale(0.82)">
              <polygon points="16,0 4,22 28,22" />
              <polygon points="16,12 0,38 32,38" />
              <polygon points="16,25 -3,54 35,54" />
            </g>
            <g transform="translate(838, 392) scale(1.05)">
              <polygon points="16,0 3,24 29,24" />
              <polygon points="16,13 0,40 32,40" />
              <polygon points="16,27 -4,58 36,58" />
            </g>
            <g transform="translate(876, 372) scale(1.22)">
              <polygon points="16,0 3,24 29,24" />
              <polygon points="16,13 0,40 32,40" />
              <polygon points="16,27 -4,58 36,58" />
            </g>
          </g>
        </g>

        <rect width="920" height="520" fill="url(#v-left-scrim)" />
        <rect width="920" height="520" fill="url(#v-bottom-scrim)" />
      </svg>
    </Transition>
  </div>
</template>

<style scoped>
.theme-scene-host {
  width: 100%;
  height: 100%;
}

.valley-art-svg {
  display: block;
  width: 100%;
  height: 100%;
}

.scene-fade-enter-active,
.scene-fade-leave-active {
  transition: opacity 0.42s ease;
}

.scene-fade-enter-from,
.scene-fade-leave-to {
  opacity: 0;
}
</style>
