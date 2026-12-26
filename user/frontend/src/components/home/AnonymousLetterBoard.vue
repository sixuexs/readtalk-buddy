<template>
  <view class="letter-board">
    <!-- 板块头 -->
    <view class="letter-head">
      <view class="letter-head__left">
        <view class="letter-head__icon">
          <text class="letter-head__emoji">💌</text>
        </view>
        <view class="letter-head__text">
          <text class="letter-head__title">匿名来信</text>
          <text class="letter-head__subtitle">把心事寄给匿名的温暖陌生人 🌙</text>
        </view>
      </view>
      <view class="letter-head__write" @click="toggleComposer">
        <text class="letter-head__write-text">{{ composerOpen ? '收起' : '✍️ 写信' }}</text>
      </view>
    </view>

    <!-- 写一封匿名来信 -->
    <view v-if="composerOpen" class="composer">
      <textarea
        class="composer__input"
        :value="letterDraft"
        placeholder="写下此刻想说的话，匿名寄给陌生人…"
        placeholder-class="composer__placeholder"
        maxlength="140"
        auto-height
        @input="onLetterDraftInput"
      ></textarea>
      <view class="composer__foot">
        <text class="composer__count">{{ letterDraft.length }} / 140</text>
        <view class="composer__send" @click="submitLetter">
          <text class="composer__send-text">寄出信件 ✨</text>
        </view>
      </view>
    </view>

    <!-- 来信列表 -->
    <view class="letter-list">
      <view v-for="letter in letters" :key="letter.id" class="letter-item">
        <view class="letter-item__top">
          <view class="letter-avatar" :style="{ background: letter.avatarBg }">
            <text class="letter-avatar__emoji">{{ letter.avatarEmoji }}</text>
          </view>
          <view class="letter-author">
            <view class="letter-author__row">
              <text class="letter-author__name">{{ letter.author }}</text>
              <view
                class="letter-author__badge"
                :style="{ background: letter.badgeBg, color: letter.badgeColor }"
              >
                <text class="letter-author__badge-text">{{ letter.starBadge }}</text>
              </view>
            </view>
            <text class="letter-author__time">{{ letter.timeText }}</text>
          </view>
          <view class="letter-topic">
            <text class="letter-topic__text">{{ letter.topic }}</text>
          </view>
        </view>

        <text class="letter-content">{{ letter.content }}</text>

        <view class="letter-actions">
          <view
            class="letter-action"
            :class="{ 'letter-action--liked': letter.liked }"
            @click="toggleLike(letter)"
          >
            <text class="letter-action__icon">{{ letter.liked ? '❤️' : '🤍' }}</text>
            <text class="letter-action__text" :class="{ 'letter-action__text--liked': letter.liked }">
              {{ letter.likes }}
            </text>
          </view>
          <view class="letter-action" @click="toggleComments(letter.id)">
            <text class="letter-action__icon">💬</text>
            <text class="letter-action__text">{{ letter.comments.length }}</text>
            <text class="letter-action__hint">{{ isExpanded(letter.id) ? '收起' : '查看评论' }}</text>
          </view>
        </view>

        <!-- 评论区 -->
        <view v-if="isExpanded(letter.id)" class="letter-comments">
          <view v-if="letter.comments.length" class="comment-list">
            <view
              v-for="c in letter.comments"
              :key="c.id"
              class="comment-item"
              :class="{ 'comment-item--mine': c.isMine }"
            >
              <view class="comment-avatar" :style="{ background: c.avatarBg }">
                <text class="comment-avatar__emoji">{{ c.avatarEmoji }}</text>
              </view>
              <view class="comment-body">
                <view class="comment-meta">
                  <text class="comment-name">{{ c.author }}</text>
                  <text class="comment-time">{{ c.timeText }}</text>
                </view>
                <text class="comment-text">{{ c.content }}</text>
              </view>
            </view>
          </view>
          <text v-else class="comment-empty">还没有人回应，来写下第一句温暖的话吧 🌱</text>

          <view class="comment-input-row">
            <input
              class="comment-input"
              type="text"
              :value="commentDrafts[letter.id] ?? ''"
              placeholder="说点什么友善的话…"
              placeholder-class="comment-placeholder"
              maxlength="60"
              confirm-type="send"
              @input="onCommentInput(letter.id, $event)"
              @confirm="sendComment(letter)"
            />
            <view class="comment-send" @click="sendComment(letter)">
              <text class="comment-send__text">发送</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <text class="letter-footnote">💡 匿名倾诉，友善回应</text>
  </view>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'

interface LetterComment {
  id: string
  author: string
  avatarEmoji: string
  avatarBg: string
  content: string
  timeText: string
  isMine?: boolean
}

interface AnonymousLetter {
  id: string
  author: string
  avatarEmoji: string
  avatarBg: string
  starBadge: string
  badgeBg: string
  badgeColor: string
  timeText: string
  topic: string
  content: string
  likes: number
  liked: boolean
  comments: LetterComment[]
}

interface AnonymousIdentity {
  name: string
  emoji: string
  bg: string
}

const identityPool: AnonymousIdentity[] = [
  { name: '匿名的月亮', emoji: '🌙', bg: 'linear-gradient(145deg, #E4DAFF, #B39BFF)' },
  { name: '匿名的晚风', emoji: '🍃', bg: 'linear-gradient(145deg, #D7F7E8, #7EE0BC)' },
  { name: '匿名的云朵', emoji: '☁️', bg: 'linear-gradient(145deg, #E3F1FF, #9CC8FF)' },
  { name: '匿名的橘子', emoji: '🍊', bg: 'linear-gradient(145deg, #FFE3C2, #FFB86B)' },
  { name: '匿名的星星', emoji: '⭐', bg: 'linear-gradient(145deg, #FFF3B8, #FFD34D)' },
]

/** 本地演示数据：匿名来信帖子列表 */
const letters = ref<AnonymousLetter[]>([
  {
    id: 'letter-1',
    author: '匿名的橘子汽水',
    avatarEmoji: '🍊',
    avatarBg: 'linear-gradient(145deg, #FFE3C2, #FFB86B)',
    starBadge: '金星 · 主动派',
    badgeBg: '#FFF3E0',
    badgeColor: '#E08A1E',
    timeText: '2 小时前',
    topic: '#破冰练习',
    content: '第一次主动约同事吃午饭，紧张到手心出汗……结果我们聊了整整一个小时！原来开口真的没有想象中那么难，给自己点个赞 🌱',
    likes: 32,
    liked: false,
    comments: [
      {
        id: 'c-1-1',
        author: '匿名的向日葵',
        avatarEmoji: '🌻',
        avatarBg: 'linear-gradient(145deg, #FFF3B8, #FFD34D)',
        content: '太棒啦！迈出第一步就是胜利，替你开心 🎉',
        timeText: '1 小时前',
      },
      {
        id: 'c-1-2',
        author: '路过的宇航员',
        avatarEmoji: '🚀',
        avatarBg: 'linear-gradient(145deg, #D9E8FF, #8FB8FF)',
        content: '我也要向你学习，明天就试试！',
        timeText: '48 分钟前',
      },
      {
        id: 'c-1-3',
        author: '匿名的薄荷糖',
        avatarEmoji: '🌿',
        avatarBg: 'linear-gradient(145deg, #D7F7E8, #7EE0BC)',
        content: '同感～其实大家都很愿意被主动邀请',
        timeText: '20 分钟前',
      },
    ],
  },
  {
    id: 'letter-2',
    author: '匿名的云朵',
    avatarEmoji: '☁️',
    avatarBg: 'linear-gradient(145deg, #E3F1FF, #9CC8FF)',
    starBadge: '水星 · 小紧张',
    badgeBg: '#E8F4FF',
    badgeColor: '#1E88E5',
    timeText: '4 小时前',
    topic: '#社恐互助',
    content: '下周要在部门会议上做汇报，一想到要面对十几双眼睛就紧张得不行……过来人有什么缓解紧张的小妙招吗？🙏',
    likes: 18,
    liked: false,
    comments: [
      {
        id: 'c-2-1',
        author: '匿名的月亮',
        avatarEmoji: '🌙',
        avatarBg: 'linear-gradient(145deg, #E4DAFF, #B39BFF)',
        content: '提前对着镜子练三遍，上台先深呼吸 3 秒，会好很多！',
        timeText: '3 小时前',
      },
      {
        id: 'c-2-2',
        author: '匿名的橡果',
        avatarEmoji: '🌰',
        avatarBg: 'linear-gradient(145deg, #F4E3D0, #D9B08C)',
        content: '把注意力放在「想分享的内容」上，而不是别人的眼神～',
        timeText: '2 小时前',
      },
      {
        id: 'c-2-3',
        author: '匿名的纸飞机',
        avatarEmoji: '✈️',
        avatarBg: 'linear-gradient(145deg, #DCEBFF, #95BCFF)',
        content: '加油！你可以的，紧张说明你很重视 💪',
        timeText: '1 小时前',
      },
    ],
  },
  {
    id: 'letter-3',
    author: '匿名的薄荷糖',
    avatarEmoji: '🌿',
    avatarBg: 'linear-gradient(145deg, #D7F7E8, #7EE0BC)',
    starBadge: '木星 · 边界感',
    badgeBg: '#E8FBF3',
    badgeColor: '#059669',
    timeText: '昨天',
    topic: '#自我成长',
    content: '今天试着拒绝了不合理的加班请求，原以为会很难开口，结果对方只说了句「好的没关系」。原来守住边界并不会失去什么，反而轻松了很多 👏',
    likes: 45,
    liked: false,
    comments: [
      {
        id: 'c-3-1',
        author: '匿名的橘子汽水',
        avatarEmoji: '🍊',
        avatarBg: 'linear-gradient(145deg, #FFE3C2, #FFB86B)',
        content: '好勇敢！学会拒绝真的是一门必修课',
        timeText: '昨天',
      },
      {
        id: 'c-3-2',
        author: '匿名的晚风',
        avatarEmoji: '🍃',
        avatarBg: 'linear-gradient(145deg, #D7F7E8, #7EE0BC)',
        content: '收藏了这句话：守住边界并不会失去什么 🌿',
        timeText: '昨天',
      },
    ],
  },
  {
    id: 'letter-4',
    author: '匿名的纸飞机',
    avatarEmoji: '✈️',
    avatarBg: 'linear-gradient(145deg, #DCEBFF, #95BCFF)',
    starBadge: '土星 · 念旧派',
    badgeBg: '#F3EEFF',
    badgeColor: '#7C3AED',
    timeText: '昨天',
    topic: '#老朋友',
    content: '鼓起勇气给三年没联系的高中好友发了条消息，没想到她秒回：「我也一直想你！」原来有些关系真的不会过期 ✉️',
    likes: 27,
    liked: false,
    comments: [
      {
        id: 'c-4-1',
        author: '匿名的向日葵',
        avatarEmoji: '🌻',
        avatarBg: 'linear-gradient(145deg, #FFF3B8, #FFD34D)',
        content: '看哭了，我也要去联系我的老同桌',
        timeText: '昨天',
      },
      {
        id: 'c-4-2',
        author: '匿名的月亮',
        avatarEmoji: '🌙',
        avatarBg: 'linear-gradient(145deg, #E4DAFF, #B39BFF)',
        content: '真好啊，友情最怕的不是距离而是不联系',
        timeText: '22 小时前',
      },
    ],
  },
  {
    id: 'letter-5',
    author: '路过的宇航员',
    avatarEmoji: '🚀',
    avatarBg: 'linear-gradient(145deg, #D9E8FF, #8FB8FF)',
    starBadge: '火星 · 求解中',
    badgeBg: '#FFE8F2',
    badgeColor: '#E91E8C',
    timeText: '2 天前',
    topic: '#沟通求助',
    content: '被人说「你想太多了」的时候，你们一般会怎么回应？每次听到这句话都有点被噎住，想听听大家的做法。',
    likes: 21,
    liked: false,
    comments: [
      {
        id: 'c-5-1',
        author: '匿名的薄荷糖',
        avatarEmoji: '🌿',
        avatarBg: 'linear-gradient(145deg, #D7F7E8, #7EE0BC)',
        content: '我会说「可能吧，不过我在意的点还挺重要的」，把话题拉回来',
        timeText: '2 天前',
      },
      {
        id: 'c-5-2',
        author: '匿名的橡果',
        avatarEmoji: '🌰',
        avatarBg: 'linear-gradient(145deg, #F4E3D0, #D9B08C)',
        content: '直接告诉对方：你这样说我会觉得自己的感受被忽略了',
        timeText: '2 天前',
      },
    ],
  },
])

/* ==================== 发帖（写一封匿名来信） ==================== */
const composerOpen = ref(false)
const letterDraft = ref('')

function toggleComposer() {
  composerOpen.value = !composerOpen.value
}

function onLetterDraftInput(e: any) {
  letterDraft.value = e?.detail?.value ?? ''
}

function pickIdentity(): AnonymousIdentity {
  const idx = Math.floor(Math.random() * identityPool.length)
  return identityPool[idx] ?? identityPool[0]!
}

function submitLetter() {
  const content = letterDraft.value.trim()
  if (!content) {
    uni.showToast({ title: '先写下想说的话吧～', icon: 'none' })
    return
  }
  const identity = pickIdentity()
  letters.value.unshift({
    id: `letter-${Date.now().toString(36)}`,
    author: identity.name,
    avatarEmoji: identity.emoji,
    avatarBg: identity.bg,
    starBadge: '新星 · 刚刚投递',
    badgeBg: '#FFE8F2',
    badgeColor: '#E91E8C',
    timeText: '刚刚',
    topic: '#匿名来信',
    content,
    likes: 0,
    liked: false,
    comments: [],
  })
  letterDraft.value = ''
  composerOpen.value = false
  uni.showToast({ title: '信件已匿名寄出 ✨', icon: 'none' })
}

/* ==================== 点赞 ==================== */
function toggleLike(letter: AnonymousLetter) {
  letter.liked = !letter.liked
  letter.likes += letter.liked ? 1 : -1
}

/* ==================== 评论 ==================== */
const expandedMap = reactive<Record<string, boolean>>({})
const commentDrafts = reactive<Record<string, string>>({})

function isExpanded(id: string): boolean {
  return !!expandedMap[id]
}

function toggleComments(id: string) {
  expandedMap[id] = !expandedMap[id]
}

function onCommentInput(id: string, e: any) {
  commentDrafts[id] = e?.detail?.value ?? ''
}

function sendComment(letter: AnonymousLetter) {
  const text = (commentDrafts[letter.id] ?? '').trim()
  if (!text) {
    uni.showToast({ title: '先写点想说的话吧～', icon: 'none' })
    return
  }
  letter.comments.push({
    id: `c-${letter.id}-${Date.now().toString(36)}`,
    author: '匿名的我',
    avatarEmoji: '🌟',
    avatarBg: 'linear-gradient(145deg, #FFE0EE, #FF9BC6)',
    content: text,
    timeText: '刚刚',
    isMine: true,
  })
  commentDrafts[letter.id] = ''
}
</script>

<style scoped>
.letter-board {
  background: #ffffff;
  border-radius: 32rpx;
  padding: 32rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.7);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

/* ========== 板块头 ========== */
.letter-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  margin-bottom: 24rpx;
}

.letter-head__left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  flex: 1;
  min-width: 0;
}

.letter-head__icon {
  width: 76rpx;
  height: 76rpx;
  border-radius: 22rpx;
  background: linear-gradient(145deg, #ffe8f2, #e8f4ff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 12rpx rgba(255, 126, 179, 0.18);
}

.letter-head__emoji {
  font-size: 38rpx;
  line-height: 1;
}

.letter-head__text {
  flex: 1;
  min-width: 0;
}

.letter-head__title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: #2a3441;
}

.letter-head__subtitle {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8e9dab;
  line-height: 1.45;
}

.letter-head__write {
  flex-shrink: 0;
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: linear-gradient(145deg, #ff9bc6, #ff6b9d);
  box-shadow: 0 4rpx 14rpx rgba(255, 107, 157, 0.25);
  transition: transform 0.15s ease;
}

.letter-head__write:active {
  transform: scale(0.95);
}

.letter-head__write-text {
  font-size: 24rpx;
  font-weight: 600;
  color: #ffffff;
  white-space: nowrap;
}

/* ========== 写一封 ========== */
.composer {
  margin-bottom: 24rpx;
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: #fff7fb;
  border: 1rpx solid rgba(255, 126, 179, 0.2);
  animation: letterFadeUp 0.25s ease;
}

.composer__input {
  width: 100%;
  min-height: 120rpx;
  box-sizing: border-box;
  font-size: 26rpx;
  line-height: 1.6;
  color: #2a3441;
}

.composer__placeholder {
  color: #b8c4d0;
  font-size: 24rpx;
}

.composer__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12rpx;
}

.composer__count {
  font-size: 20rpx;
  color: #a8b4c0;
}

.composer__send {
  padding: 10rpx 26rpx;
  border-radius: 999rpx;
  background: linear-gradient(145deg, #6bb8ff, #3b9eff);
  box-shadow: 0 4rpx 12rpx rgba(59, 158, 255, 0.25);
  transition: transform 0.15s ease;
}

.composer__send:active {
  transform: scale(0.95);
}

.composer__send-text {
  font-size: 24rpx;
  font-weight: 600;
  color: #ffffff;
}

/* ========== 来信列表 ========== */
.letter-list {
  display: grid;
  grid-template-columns: 1fr;
  gap: 20rpx;
}

.letter-item {
  padding: 24rpx;
  border-radius: 24rpx;
  background: #fbfbfe;
  border: 1rpx solid #f1edf7;
}

.letter-item__top {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.letter-avatar {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.letter-avatar__emoji {
  font-size: 34rpx;
  line-height: 1;
}

.letter-author {
  flex: 1;
  min-width: 0;
}

.letter-author__row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-wrap: wrap;
}

.letter-author__name {
  font-size: 26rpx;
  font-weight: 600;
  color: #2a3441;
}

.letter-author__badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
}

.letter-author__badge-text {
  font-size: 18rpx;
  font-weight: 600;
}

.letter-author__time {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: #a0acb8;
}

.letter-topic {
  flex-shrink: 0;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: #eff6ff;
}

.letter-topic__text {
  font-size: 20rpx;
  color: #3b82d6;
  font-weight: 500;
}

.letter-content {
  display: block;
  margin-top: 18rpx;
  font-size: 26rpx;
  line-height: 1.7;
  color: #3a4858;
  white-space: pre-wrap;
  word-break: break-word;
}

.letter-actions {
  display: flex;
  align-items: center;
  gap: 28rpx;
  margin-top: 20rpx;
}

.letter-action {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 6rpx 4rpx;
  transition: transform 0.15s ease;
}

.letter-action:active {
  transform: scale(0.94);
}

.letter-action__icon {
  font-size: 26rpx;
  line-height: 1;
}

.letter-action--liked .letter-action__icon {
  animation: heartPop 0.3s ease;
}

.letter-action__text {
  font-size: 22rpx;
  color: #6b7c8d;
  font-weight: 500;
}

.letter-action__text--liked {
  color: #ff5c9a;
}

.letter-action__hint {
  font-size: 20rpx;
  color: #a0acb8;
}

/* ========== 评论区 ========== */
.letter-comments {
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx dashed #e8eef5;
  animation: letterFadeUp 0.25s ease;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.comment-item {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
}

.comment-avatar {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.comment-avatar__emoji {
  font-size: 22rpx;
  line-height: 1;
}

.comment-body {
  flex: 1;
  min-width: 0;
}

.comment-meta {
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.comment-name {
  font-size: 22rpx;
  font-weight: 600;
  color: #5c6b7a;
}

.comment-item--mine .comment-name {
  color: #ff5c9a;
}

.comment-time {
  font-size: 18rpx;
  color: #b0bcc8;
}

.comment-text {
  display: block;
  margin-top: 4rpx;
  font-size: 24rpx;
  line-height: 1.55;
  color: #3a4858;
  word-break: break-word;
}

.comment-empty {
  display: block;
  padding: 8rpx 0 4rpx;
  font-size: 22rpx;
  color: #a0acb8;
  text-align: center;
}

.comment-input-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-top: 18rpx;
}

.comment-input {
  flex: 1;
  min-width: 0;
  height: 64rpx;
  padding: 0 20rpx;
  box-sizing: border-box;
  background: #ffffff;
  border: 1rpx solid #e6eef5;
  border-radius: 32rpx;
  font-size: 24rpx;
  color: #2a3441;
}

.comment-placeholder {
  color: #b0bcc8;
  font-size: 22rpx;
}

.comment-send {
  flex-shrink: 0;
  height: 64rpx;
  padding: 0 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 32rpx;
  background: linear-gradient(145deg, #6bb8ff, #3b9eff);
  transition: transform 0.15s ease;
}

.comment-send:active {
  transform: scale(0.95);
}

.comment-send__text {
  font-size: 24rpx;
  font-weight: 600;
  color: #ffffff;
}

.letter-footnote {
  display: block;
  margin-top: 20rpx;
  font-size: 20rpx;
  color: #a8b4c0;
  text-align: center;
}

@keyframes letterFadeUp {
  from {
    opacity: 0;
    transform: translateY(12rpx);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes heartPop {
  0% {
    transform: scale(1);
  }
  50% {
    transform: scale(1.35);
  }
  100% {
    transform: scale(1);
  }
}

/* ========== 宽屏适配 ========== */
@media (min-width: 768px) {
  .letter-board {
    padding: 24px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .letter-head {
    gap: 12px;
    margin-bottom: 16px;
  }

  .letter-head__left {
    gap: 12px;
  }

  .letter-head__icon {
    width: 44px;
    height: 44px;
    border-radius: 12px;
  }

  .letter-head__emoji {
    font-size: 22px;
  }

  .letter-head__title {
    font-size: 17px;
  }

  .letter-head__subtitle {
    margin-top: 2px;
    font-size: 12px;
  }

  .letter-head__write {
    padding: 8px 16px;
  }

  .letter-head__write-text {
    font-size: 13px;
  }

  .composer {
    margin-bottom: 16px;
    padding: 12px 14px;
    border-radius: 14px;
  }

  .composer__input {
    min-height: 72px;
    font-size: 14px;
  }

  .composer__placeholder {
    font-size: 13px;
  }

  .composer__count {
    font-size: 11px;
  }

  .composer__send {
    padding: 6px 16px;
  }

  .composer__send-text {
    font-size: 13px;
  }

  .letter-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
    align-items: start;
  }

  .letter-item {
    padding: 16px;
    border-radius: 14px;
    border-width: 1px;
  }

  .letter-item__top {
    gap: 10px;
  }

  .letter-avatar {
    width: 40px;
    height: 40px;
  }

  .letter-avatar__emoji {
    font-size: 20px;
  }

  .letter-author__row {
    gap: 6px;
  }

  .letter-author__name {
    font-size: 14px;
  }

  .letter-author__badge {
    padding: 1px 8px;
  }

  .letter-author__badge-text {
    font-size: 11px;
  }

  .letter-author__time {
    margin-top: 2px;
    font-size: 11px;
  }

  .letter-topic {
    padding: 3px 10px;
  }

  .letter-topic__text {
    font-size: 11px;
  }

  .letter-content {
    margin-top: 12px;
    font-size: 14px;
    line-height: 1.65;
  }

  .letter-actions {
    gap: 20px;
    margin-top: 14px;
  }

  .letter-action__icon {
    font-size: 15px;
  }

  .letter-action__text {
    font-size: 12px;
  }

  .letter-action__hint {
    font-size: 11px;
  }

  .letter-comments {
    margin-top: 14px;
    padding-top: 14px;
  }

  .comment-list {
    gap: 10px;
  }

  .comment-item {
    gap: 8px;
  }

  .comment-avatar {
    width: 26px;
    height: 26px;
  }

  .comment-avatar__emoji {
    font-size: 13px;
  }

  .comment-meta {
    gap: 6px;
  }

  .comment-name {
    font-size: 12px;
  }

  .comment-time {
    font-size: 10px;
  }

  .comment-text {
    margin-top: 2px;
    font-size: 13px;
  }

  .comment-empty {
    font-size: 12px;
  }

  .comment-input-row {
    gap: 8px;
    margin-top: 12px;
  }

  .comment-input {
    height: 36px;
    padding: 0 14px;
    border-radius: 18px;
    font-size: 13px;
  }

  .comment-placeholder {
    font-size: 12px;
  }

  .comment-send {
    height: 36px;
    padding: 0 14px;
    border-radius: 18px;
  }

  .comment-send__text {
    font-size: 13px;
  }

  .letter-footnote {
    margin-top: 14px;
    font-size: 11px;
  }
}

@media (min-width: 1400px) {
  .letter-list {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
