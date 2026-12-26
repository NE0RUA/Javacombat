import { createRouter, createWebHistory } from 'vue-router'
import WorldMapView from './views/WorldMapView.vue'
import TutorialView from './views/TutorialView.vue'
import ArenaView from './views/ArenaView.vue'
import CodeForgeView from './views/CodeForgeView.vue'
import RpgBattleView from './views/RpgBattleView.vue'
import GrimoireView from './views/GrimoireView.vue'
import ExamTowerView from './views/ExamTowerView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'map', component: WorldMapView },
    { path: '/tutorial', name: 'tutorial', component: TutorialView },
    { path: '/arena/:levelId?', name: 'arena', component: ArenaView },
    { path: '/forge/:labId?', name: 'forge', component: CodeForgeView },
    { path: '/battle/:unitId', name: 'battle', component: RpgBattleView },
    { path: '/grimoire', name: 'grimoire', component: GrimoireView },
    { path: '/exams/:paperId?', name: 'exams', component: ExamTowerView },
  ],
})
