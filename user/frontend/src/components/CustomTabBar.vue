<template>
  <!-- 小程序：cover-view 才能盖住 canvas 等原生组件 -->
  <!-- #ifdef MP-WEIXIN -->
  <cover-view class="tab-bar-wrapper tab-bar-wrapper--cover">
    <cover-view class="tab-bar">
      <cover-view
        v-for="(item, index) in tabList"
        :key="index"
        class="tab-item"
        :class="{ 'tab-item--middle': item.isMiddle }"
        @tap="onTabItemTap(item)"
      >
        <cover-view v-if="item.isMiddle" class="tab-item__middle-spacer" />
        <cover-view v-else class="tab-item__normal">
          <cover-image
            class="tab-icon"
            :class="{ 'tab-icon--active': currentIndex === index }"
            :src="currentIndex === index ? item.activeSrc : item.normalSrc"
          />
          <cover-view
            class="tab-text"
            :style="{ color: currentIndex === index ? selectedColor : color }"
          >
            {{ item.text }}
          </cover-view>
        </cover-view>
      </cover-view>
    </cover-view>
    <cover-view class="middle-btn" @tap="handleMiddleTabClick">
      <cover-image class="middle-btn-icon" :src="middleTab.activeSrc" />
      <cover-view class="middle-btn-text">{{ middleTab.text }}</cover-view>
    </cover-view>
    <cover-view class="safe-area-placeholder" />
  </cover-view>
  <!-- #endif -->

  <!-- #ifndef MP-WEIXIN -->
  <view class="tab-bar-wrapper">
    <view class="tab-bar">
      <view
        v-for="(item, index) in tabList"
        :key="index"
        class="tab-item"
        :class="{ 'tab-item--middle': item.isMiddle }"
        @click="onTabItemTap(item)"
      >
        <view v-if="item.isMiddle" class="tab-item__middle-spacer" />
        <template v-else>
          <image
            class="tab-icon"
            :class="{ 'tab-icon--active': currentIndex === index }"
            :src="currentIndex === index ? item.activeSrc : item.normalSrc"
            mode="aspectFit"
          />
          <text
            class="tab-text"
            :style="{ color: currentIndex === index ? selectedColor : color }"
          >
            {{ item.text }}
          </text>
        </template>
      </view>
    </view>
    <view class="middle-btn" @click="handleMiddleTabClick">
      <image
        class="middle-btn-icon"
        :src="middleTab.activeSrc"
        mode="aspectFit"
      />
      <text class="middle-btn-text">{{ middleTab.text }}</text>
    </view>
    <view class="safe-area-placeholder" />
  </view>
  <!-- #endif -->
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'

const tabList = [
  {
    pagePath: '/pages/home/home',
    text: '首页',
    isMiddle: false,
    normalSrc: '/static/bottom_bar/首页.png',
    activeSrc: '/static/bottom_bar/首页.png',
  },
  {
    pagePath: '/pages/social/social',
    text: '社交记录',
    isMiddle: false,
    normalSrc: '/static/bottom_bar/社交记录.png',
    activeSrc: '/static/bottom_bar/社交记录.png',
  },
  {
    pagePath: '/pages/relation/relation',
    text: '关系图谱',
    isMiddle: true,
    normalSrc: '/static/bottom_bar/关系图谱.png',
    activeSrc: '/static/bottom_bar/关系图谱.png',
  },
  {
    pagePath: '/pages/simulation/simulation',
    text: '情景模拟',
    isMiddle: false,
    normalSrc: '/static/bottom_bar/情景模拟.png',
    activeSrc: '/static/bottom_bar/情景模拟.png',
  },
  {
    pagePath: '/pages/profile/profile',
    text: '个人中心',
    isMiddle: false,
    normalSrc: '/static/bottom_bar/个人中心.png',
    activeSrc: '/static/bottom_bar/个人中心.png',
  },
]

const color = '#A8BAC4'
const selectedColor = '#6BB9D6'

const middleTab = tabList.find((item) => item.isMiddle)!

const currentIndex = ref(0)

function syncActiveIndex() {
  const pages = getCurrentPages()
  const route = pages[pages.length - 1]?.route
  const idx = tabList.findIndex((item) => item.pagePath === `/${route}`)
  if (idx !== -1) {
    currentIndex.value = idx
  }
}

syncActiveIndex()

onShow(() => {
  syncActiveIndex()
})

function onTabItemTap(item: typeof tabList[0]) {
  if (item.isMiddle) return
  handleTabClick(item)
}

function handleMiddleTabClick() {
  handleTabClick(middleTab)
}

let isSwitching = false
function handleTabClick(item: typeof tabList[0]) {
  if (isSwitching) return
  isSwitching = true
  uni.$emit('tab-switch')
  setTimeout(() => {
    uni.switchTab({
      url: item.pagePath,
    })
    isSwitching = false
  }, 300)
}
</script>

<style scoped>
/* ========== 底部导航栏容器：固定在视口底部 ========== */
.tab-bar-wrapper {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  z-index: 99999;
  padding-top: 30rpx;
  box-sizing: border-box;
}

.tab-bar-wrapper--cover {
  z-index: 99999;
}

.tab-bar {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-around;
  height: 100rpx;
  background-color: #ffffff;
  position: relative;
}

/* #ifndef MP-WEIXIN */
.tab-bar {
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.06);
}
/* #endif */

.tab-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  position: relative;
  height: 100rpx;
}

.tab-item--middle {
  pointer-events: none;
}

.tab-item__middle-spacer {
  width: 100%;
  height: 100%;
}

.tab-item__normal {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
}

.tab-icon {
  width: 44rpx;
  height: 44rpx;
  margin-bottom: 12rpx;
}

.tab-icon--active {
  margin-bottom: 18rpx;
}

.tab-text {
  font-size: 20rpx;
  line-height: 20rpx;
  text-align: center;
}

/* 中间「关系图谱」凸起按钮：挂在 wrapper 上，避免被 tab-bar 裁切 */
.middle-btn {
  position: absolute;
  top: 0;
  left: 50%;
  width: 110rpx;
  height: 110rpx;
  margin-left: -55rpx;
  border-radius: 55rpx;
  background: linear-gradient(135deg, #b3d9ff, #aae2b4);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  z-index: 2;
}

/* #ifdef MP-WEIXIN */
.middle-btn {
  background-color: #b3d9ff;
}
/* #endif */

.middle-btn-icon {
  width: 44rpx;
  height: 44rpx;
}

.middle-btn-text {
  font-size: 18rpx;
  color: #ffffff;
  margin-top: 2rpx;
  line-height: 18rpx;
  text-align: center;
}

.safe-area-placeholder {
  height: constant(safe-area-inset-bottom);
  height: env(safe-area-inset-bottom);
  background-color: #ffffff;
}

@media (min-width: 768px) {
  .tab-bar-wrapper {
    padding-top: 20px;
  }

  .tab-bar {
    height: 56px;
    padding: 0 24px;
  }

  .tab-item {
    height: 56px;
  }

  .tab-icon {
    width: 22px;
    height: 22px;
    margin-bottom: 4px;
  }

  .tab-text {
    font-size: 12px;
    line-height: 12px;
  }

  .middle-btn {
    width: 64px;
    height: 64px;
    margin-left: -32px;
    top: 0;
    border-radius: 32px;
  }

  .middle-btn-icon {
    width: 26px;
    height: 26px;
  }

  .middle-btn-text {
    font-size: 11px;
    line-height: 11px;
  }
}
</style>
