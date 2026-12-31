<script setup lang="ts">
import { ref } from 'vue';
import CharactersTab from './components/CharactersTab.vue';
import SimulationConfigTab from './components/SimulationConfigTab.vue';

const activeTab = ref('characters');
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>内容配置</h2>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="module-tabs">
      <el-tab-pane label="虚拟人物库" name="characters">
        <CharactersTab />
      </el-tab-pane>
      <el-tab-pane label="情景模拟配置" name="config">
        <SimulationConfigTab />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
