const dbx = db.getSiblingDB('readtalk_buddy');
const NOW_MS = Date.parse('2026-12-27T08:30:00Z');
const DAY = 86400000;

function mulberry32(a) {
  return function () {
    a |= 0; a = a + 0x6D2B79F5 | 0;
    var t = Math.imul(a ^ a >>> 15, 1 | a);
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
    return ((t ^ t >>> 14) >>> 0) / 4294967296;
  };
}
const rnd = mulberry32(20261227);
function rint(min, max) { return Math.floor(rnd() * (max - min + 1)) + min; }
function pick(arr) { return arr[Math.floor(rnd() * arr.length)]; }
function clamp(x, lo, hi) { return Math.max(lo, Math.min(hi, Math.round(x))); }
function dayKey(ms) { return new Date(ms + 8 * 3600000).toISOString().slice(0, 10); }
function dimsOf(c, l, e, i, r) { return { clarity: c, logicality: l, empathyListening: e, interactivity: i, relaxation: r }; }
function cidFor(i, arr) { return rnd() < 0.55 ? arr[i % arr.length] : null; }

const THEMES = ['书友初识', '读书交流', '读后感分享', '书友论道', '茶歇闲聊'];
const PERSONALITIES = ['乐观开朗自来熟', '不善交际慢热', '幽默风趣社牛', '沉稳内敛观察者'];
const SUB_DIMS = {
  filler_control: 'clarity', point_first: 'clarity', concrete_wording: 'clarity',
  claim_evidence: 'logicality', structure_linking: 'logicality', self_consistency: 'logicality',
  emotion_naming: 'empathyListening', paraphrase: 'empathyListening', empathic_followup: 'empathyListening',
  active_questioning: 'interactivity', topic_driving: 'interactivity', turn_giving: 'interactivity', silence_handling: 'interactivity',
  less_hedging: 'relaxation', self_disclosure: 'relaxation', non_defensive: 'relaxation'
};
const DIM_CN = { clarity: '表达清晰度', logicality: '逻辑思辨力', empathyListening: '共情与倾听', interactivity: '互动积极性', relaxation: '情绪松弛度' };
const SKILL_CN = {
  filler_control: '填充词控制', point_first: '观点先行', concrete_wording: '用词具体',
  claim_evidence: '观点-论据配对', structure_linking: '结构连接', self_consistency: '前后自洽',
  emotion_naming: '情绪命名', paraphrase: '复述确认', empathic_followup: '共情追问',
  active_questioning: '主动提问', topic_driving: '话题推动', turn_giving: '发言权让渡', silence_handling: '冷场处理',
  less_hedging: '减少道歉退缩词', self_disclosure: '敢于自我表露', non_defensive: '被质疑不防御'
};

const SCENES = {
  '书友初识': {
    open: ['你好，我是{name}，刚加入读书会，平时喜欢读点书，你也是吗？', '嗨，第一次在活动上见到你，我是{name}，你平时喜欢看什么书？'],
    follow: ['那你最近在读什么书？有没有想推荐的？', '你一般喜欢哪一类书呀？科幻还是文学？'],
    invite: ['下周读书会有个分享环节，你愿意来吗？', '有空可以交换一下书单，你愿意吗？']
  },
  '读书交流': {
    open: ['最近在读《三体》，黑暗森林那段你看过吗？我是{name}。', '我在读《活着》，福贵的一生太让人唏嘘了。你觉得呢？我是{name}。'],
    follow: ['你觉得书里哪个情节最打动你？', '如果是你，会怎么理解主角的选择？'],
    invite: ['周末我约了几个书友聊这本书，你要一起吗？', '我打算写篇读书笔记，你愿意一起交流吗？']
  },
  '读后感分享': {
    open: ['刚读完《小王子》，想听听你的感受，我是{name}。', '读完《围城》挺有感触的，你觉得结尾想表达什么？'],
    follow: ['你觉得书里哪个角色最真实？', '这本书对你来说最大的收获是什么？'],
    invite: ['我想在读书会上分享这本，你要不要也来讲讲？', '我准备整理一份读后感，你愿意帮我看看吗？']
  },
  '书友论道': {
    open: ['有人说 AI 会让深度阅读消失，你怎么看？我是{name}。', '大家总聊碎片化阅读，你觉得短视频时代还需要认真读书吗？'],
    follow: ['你更看重读书的数量还是深度？', '如果只能保留一个阅读习惯，你会选什么？'],
    invite: ['下期讨论主题是“阅读与专注”，你来参加吗？', '我们想组个小型辩论，你愿意加入吗？']
  },
  '茶歇闲聊': {
    open: ['休息一下，我是{name}，你平时除了读书还有什么爱好？', '周末你一般怎么安排？我最近在学做手冲咖啡。'],
    follow: ['你最近有没有特别放松的时刻？', '平时工作忙吗，怎么平衡阅读和休息？'],
    invite: ['下次活动结束后一起喝杯咖啡？', '我们几个书友常去楼下坐坐，你也来吧？']
  }
};

const SELF_LOW = ['你好……我也喜欢看书，不过平时看得不算多。', '最近在读一本朋友推荐的，还没看完，不太好意思说。', '可以的，我尽量去，谢谢你。'];
const SELF_MID = ['你好，我也喜欢读书，最近在读《活着》，挺有感触的。', '我最近在读《三体》，里面的想象力很震撼，你呢？', '好啊，如果时间合适我会去的，谢谢你的邀请。'];
const SELF_HIGH = ['你好！我也特别喜欢看书，最近刚读完《三体》，正在找书友聊一聊。', '我最近在读《活着》，对福贵后半生的选择印象很深。你最喜欢哪本书？', '很愿意，读书会我基本每次都参加。你这次准备分享哪一本？'];

const CONTACT_POOL = ['沈知遥', '陆明川', '苏婉', '周予安', '许嘉木', '宋清欢', '江宁', '顾言', '林知夏', '程野', '钟意', '方可', '叶南', '贺川', '白露', '孟夏', '秦朗', '温言', '梁书', '夏至', '纪宁', '邵安', '乔安', '徐来'];
const CONTACT_REL = ['朋友', '同学', '同事', '书友'];
const CONTACT_INTEREST_POOL = ['阅读', '科幻', '摄影', '咖啡', '徒步', '电影', '音乐', '写作', '历史', '旅行'];

const USERS = [
  { id: 6, username: 'linxi', nickname: '林溪', regDaysAgo: 62, lastDaysAgo: 1, sessions: 16, baseline: 67, bio: '喜欢在通勤路上读小说，想认识更多书友。' },
  { id: 7, username: 'chenmo', nickname: '陈默', regDaysAgo: 60, lastDaysAgo: 38, sessions: 4, baseline: 56, bio: '慢热型读者，偶尔看看散文。' },
  { id: 8, username: 'zhaoyue', nickname: '赵悦', regDaysAgo: 47, lastDaysAgo: 2, sessions: 14, baseline: 70, bio: '读书会常客，偏爱文学与人物传记。' },
  { id: 9, username: 'suning', nickname: '苏宁', regDaysAgo: 45, lastDaysAgo: 24, sessions: 6, baseline: 61, bio: '最近在培养阅读习惯。' },
  { id: 10, username: 'heyan', nickname: '何研', regDaysAgo: 32, lastDaysAgo: 9, sessions: 8, baseline: 64, bio: '产品设计从业者，喜欢看思维类书籍。' },
  { id: 11, username: 'wangyu', nickname: '王宇', regDaysAgo: 30, lastDaysAgo: 1, sessions: 12, baseline: 68, bio: '每周至少一场模拟训练，希望表达更清楚。' },
  { id: 12, username: 'liujia', nickname: '刘佳', regDaysAgo: 22, lastDaysAgo: 18, sessions: 2, baseline: 52, bio: '朋友推荐来的，还在摸索怎么用。' },
  { id: 13, username: 'xiaofan', nickname: '肖帆', regDaysAgo: 15, lastDaysAgo: 13, sessions: 3, baseline: 55, bio: '技术岗，想练练日常沟通。' },
  { id: 14, username: 'tangtang', nickname: '唐糖', regDaysAgo: 14, lastDaysAgo: 6, sessions: 7, baseline: 63, bio: '爱看散文和旅行随笔，喜欢轻松的聊天氛围。' },
  { id: 15, username: 'gulin', nickname: '顾林', regDaysAgo: 5, lastDaysAgo: 0, sessions: 5, baseline: 59, bio: '新加入，想先熟悉一下训练节奏。' },
  { id: 16, username: 'zhouzhou', nickname: '周舟', regDaysAgo: 2, lastDaysAgo: 2, sessions: 0, baseline: 60, bio: '刚注册，还没开始第一次训练。' }
];

const demo = dbx.user_account.findOne({ username: 'demo' });
const hash = demo.passwordHash;
const ids = USERS.map(function (u) { return u.id; });
const names = USERS.map(function (u) { return u.username; });

// 幂等：清理旧的种子数据
dbx.user_account.deleteMany({ username: { $in: names } });
dbx.user_profile.deleteMany({ userId: { $in: ids } });
dbx.user_profile.deleteMany({ _id: { $regex: '^profile-u' } });
dbx.conversation.deleteMany({ userId: { $in: ids } });
dbx.conversation.deleteMany({ _id: { $regex: '^seed-u' } });
dbx.contacts.deleteMany({ userId: { $in: ids } });
dbx.contacts.deleteMany({ _id: { $regex: '^seed-u' } });

const summary = [];

USERS.forEach(function (u, uIdx) {
  const regMs = NOW_MS - u.regDaysAgo * DAY + rint(1, 4) * 3600000;
  const lastMs = u.sessions > 0
    ? NOW_MS - u.lastDaysAgo * DAY + rint(0, 3) * 3600000 + rint(0, 50) * 60000
    : regMs;

  // 用户账号
  dbx.user_account.insertOne({
    _id: Long.fromNumber(u.id),
    username: u.username,
    passwordHash: hash,
    nickname: u.nickname,
    avatar: '',
    enabled: true,
    tokenVersion: 0,
    createdAt: new Date(regMs),
    updatedAt: new Date(regMs + 60000),
    lastLoginAt: new Date(Math.max(regMs + 900000, lastMs + (u.sessions > 0 ? 60000 : 0)))
  });

  if (u.sessions === 0) {
    summary.push({ id: u.id, username: u.username, sessions: 0, regDaysAgo: u.regDaysAgo, activeDaysAgo: u.regDaysAgo });
    return;
  }

  // 联系人
  const contactCount = Math.max(2, Math.min(4, Math.floor(u.sessions / 4) + 2));
  const myContacts = [];
  const startPool = (uIdx * 3) % CONTACT_POOL.length;
  for (let i = 0; i < contactCount; i++) {
    const cname = CONTACT_POOL[(startPool + i) % CONTACT_POOL.length];
    const cid = 'seed-u' + u.id + '-c' + (i + 1);
    const lastContactDays = clamp(Math.ceil((NOW_MS - lastMs) / DAY) + rint(0, 4), 0, 45);
    const intimacy = clamp(82 - i * 12 - lastContactDays * 0.4 + rint(-6, 6), 25, 92);
    const ints = [pick(CONTACT_INTEREST_POOL), pick(CONTACT_INTEREST_POOL)];
    const inter = [];
    for (let k = 0; k < 3; k++) {
      inter.push({
        type: pick(['聊天', '见面', '情景模拟']),
        summary: cname + ' 交流近况',
        time: new Date(lastMs - (k + 1) * rint(2, 6) * DAY)
      });
    }
    dbx.contacts.insertOne({
      _id: cid,
      userId: Long.fromNumber(u.id),
      name: cname,
      relationType: pick(CONTACT_REL),
      avatar: '',
      interests: Array.from(new Set(ints)),
      labels: [pick(['书友', '老同学', '同事', '跑友'])],
      personality: pick(['温和耐心', '开朗健谈，爱分享', '安静细致', '幽默直率']),
      note: pick(['读书会的搭子', '经常一起吃饭', '可以聊书和电影', '最近联系少了些']),
      intimacy: intimacy,
      birthday: new Date(Date.UTC(1988 + (u.id % 8), rint(0, 11), rint(1, 27), 16, 0, 0)),
      lastContactDays: lastContactDays,
      interactions: inter,
      warning: false,
      recovering: false,
      suppressWarning: false,
      createdAt: new Date(regMs + DAY),
      updatedAt: new Date(lastMs),
      _class: 'com.backend.document.ContactDocument'
    });
    myContacts.push(cid);
  }

  // 会话
  const sessions = [];
  for (let i = 0; i < u.sessions; i++) {
    let ts;
    if (u.sessions === 1) ts = lastMs;
    else if (i === u.sessions - 1) ts = lastMs - rint(0, 12) * 60000;
    else {
      const span = Math.max(lastMs - regMs - 3600000, 3600000);
      const frac = (i + 0.35 + rint(0, 20) / 100) / u.sessions;
      ts = regMs + 3600000 + Math.floor(span * Math.min(0.95, frac));
    }

    const progress = u.sessions > 1 ? i / (u.sessions - 1) : 0.5;
    const theme = THEMES[(uIdx + i) % THEMES.length];
    const personality = PERSONALITIES[(uIdx + i * 2) % PERSONALITIES.length];
    const score = clamp(u.baseline + progress * 14 + rint(-4, 4), 32, 94);
    const cName = myContacts[i % myContacts.length];
    const tier = score < 58 ? 'low' : (score < 75 ? 'mid' : 'high');
    const scene = SCENES[theme];
    const selfPool = tier === 'low' ? SELF_LOW : (tier === 'mid' ? SELF_MID : SELF_HIGH);
    const open = pick(scene.open).replace('{name}', u.nickname);
    const follow = pick(scene.follow);
    const invite = pick(scene.invite);
    const self1 = selfPool[0], self2 = selfPool[1], self3 = selfPool[2];
    const msgTexts = [open, self1, follow, self2, invite, self3];
    const messages = msgTexts.map(function (content, idx) {
      return {
        messageOrder: idx + 1,
        role: idx % 2 === 0 ? 'other' : 'self',
        avatar: '',
        content: content,
        timestamp: ts + (idx + 1) * 45000
      };
    });

    const clarity = clamp(score + rint(-5, 9), 25, 98);
    const logicality = clamp(score + rint(-9, 6), 25, 98);
    const empathyListening = clamp(score + rint(-10, 5), 25, 98);
    const interactivity = clamp(score + rint(-8, 8), 25, 98);
    const relaxation = clamp(score + rint(-4, 10), 25, 98);
    const dims = { clarity: clarity, logicality: logicality, empathyListening: empathyListening, interactivity: interactivity, relaxation: relaxation };
    const subScores = {};
    Object.keys(SUB_DIMS).forEach(function (k) {
      subScores[k] = clamp(dims[SUB_DIMS[k]] + rint(-11, 9), 25, 98);
    });

    const comment = tier === 'low'
      ? '开场略显紧张，表达偏短，话题推进不足；建议先准备一句完整的开场，并向对方回问一个问题。'
      : (tier === 'mid'
        ? '回应比较自然，能围绕主题展开；可以增加复述确认与情绪命名，让对话更有来有往。'
        : '表达清晰直接，能主动提问并推进话题，共情回应也较具体；继续保持并尝试在转折处做小结。');
    const strengths = tier === 'low' ? ['态度真诚', '愿意回应'] : (tier === 'mid' ? ['回应自然', '切题'] : ['表达清晰', '互动积极', '共情具体']);
    const suggestions = tier === 'low' ? ['把一句话说完整', '主动提问'] : (tier === 'mid' ? ['复述确认', '情绪命名'] : ['结构连接', '被质疑不防御']);

    const evaluation = {
      clarity: clarity, logicality: logicality, empathyListening: empathyListening,
      interactivity: interactivity, relaxation: relaxation,
      comment: comment, strengths: strengths, suggestions: suggestions,
      subScores: subScores,
      evidence: [
        {
          subSkill: 'active_questioning', messageOrder: 4,
          quote: self2.slice(0, 30),
          issue: '表达完自己的看法后没有向对方回问，话题容易中断。',
          rewrite: self2 + ' 你怎么看？',
          polarity: 'negative'
        },
        {
          subSkill: 'emotion_naming', messageOrder: 2,
          quote: self1.slice(0, 30),
          issue: '回应内容较直接，未先接住对方的情绪或兴趣。',
          rewrite: '听起来你很喜欢这本书！我也觉得故事很吸引人，' + self1,
          polarity: 'negative'
        }
      ]
    };

    const sid = 'seed-u' + u.id + '-s' + (i + 1);
    const focusSub = (i === u.sessions - 1 && u.sessions >= 6) ? 'active_questioning' : null;
    dbx.conversation.insertOne({
      _id: sid,
      userId: Long.fromNumber(u.id),
      theme: theme,
      personality: personality,
      systemPrompt: '你是「' + theme + '」情景中的书友，性格' + personality + '。请自然、友好地与用户对话，保持场景真实。',
      score: score,
      evaluation: evaluation,
      origin: rnd() < 0.12 ? 'offline' : 'simulation',
      relatedContactId: cidFor(i, myContacts),
      focusSubSkill: focusSub,
      focusBaseline: focusSub ? clamp(score - 6, 20, 90) : null,
      messages: messages,
      createdAt: new Date(ts),
      updatedAt: new Date(ts + 8 * 60000),
      _class: 'com.backend.document.ConversationDocument'
    });

    sessions.push({
      id: sid, theme: theme, score: score, clarity: clarity, logicality: logicality,
      empathyListening: empathyListening, interactivity: interactivity, relaxation: relaxation,
      subScores: subScores, createdMs: ts, date: new Date(ts)
    });
  }

  // 画像（按真实会话计算）
  const n = sessions.length;
  const avg = function (arr) { return Math.round(arr.reduce(function (a, b) { return a + b; }, 0) / arr.length); };
  const avgClarity = avg(sessions.map(function (s) { return s.clarity; }));
  const avgLogicality = avg(sessions.map(function (s) { return s.logicality; }));
  const avgEmpathy = avg(sessions.map(function (s) { return s.empathyListening; }));
  const avgInter = avg(sessions.map(function (s) { return s.interactivity; }));
  const avgRelax = avg(sessions.map(function (s) { return s.relaxation; }));
  const overallScore = avg(sessions.map(function (s) { return s.score; }));

  const scoreHistory = sessions.slice().reverse().map(function (s) {
    return {
      sessionId: s.id, theme: s.theme, score: s.score, clarity: s.clarity, logicality: s.logicality,
      empathyListening: s.empathyListening, interactivity: s.interactivity, relaxation: s.relaxation,
      scoredAt: s.date
    };
  });

  const subSkillAverages = {}, subSkillSampleCount = {};
  Object.keys(SUB_DIMS).forEach(function (k) {
    const vals = sessions.map(function (s) { return s.subScores[k]; }).filter(function (v) { return v !== null && v !== undefined; });
    subSkillAverages[k] = vals.length ? Math.round(vals.reduce(function (a, b) { return a + b; }, 0) / vals.length) : null;
    subSkillSampleCount[k] = vals.length;
  });
  const badges = [];
  if (n >= 2) {
    const ranked = Object.keys(subSkillAverages)
      .filter(function (k) { return subSkillAverages[k] >= 68; })
      .sort(function (a, b) { return subSkillAverages[b] - subSkillAverages[a]; })
      .slice(0, 4);
    ranked.forEach(function (k) {
      badges.push({
        subSkill: k,
        level: subSkillAverages[k] >= 85 ? 2 : 1,
        achievedAt: sessions[Math.min(1, n - 1)].date,
        lastUpgradedAt: sessions[n - 1].date
      });
    });
  }

  const daySet = Array.from(new Set(sessions.map(function (s) { return dayKey(s.createdMs); }))).sort();
  let best = 1, cur = 1;
  for (let i = 1; i < daySet.length; i++) {
    const prev = Date.parse(daySet[i - 1] + 'T00:00:00Z');
    const now = Date.parse(daySet[i] + 'T00:00:00Z');
    if (now - prev === DAY) cur++; else cur = 1;
    if (cur > best) best = cur;
  }
  const lk = dayKey(lastMs);
  const lastActiveDate = new Date(Date.UTC(
    Number(lk.slice(0, 4)), Number(lk.slice(5, 7)) - 1, Number(lk.slice(8, 10)), 0, 0, 0
  ) - 8 * 3600000);

  const dm = dimsOf(avgClarity, avgLogicality, avgEmpathy, avgInter, avgRelax);
  const strengthDims = Object.keys(dm).sort(function (a, b) { return dm[b] - dm[a]; });
  const topStrengths = strengthDims.slice(0, 2).map(function (k) { return DIM_CN[k]; });
  const topWeaknesses = strengthDims.slice(-2).map(function (k) { return DIM_CN[k]; });

  const level = overallScore < 60 ? '起步' : (overallScore < 72 ? '进阶' : '稳定');
  const assessment = u.nickname + ' 已完成 ' + n + ' 场训练，综合分 ' + overallScore + '，当前处于「' + level + '」阶段。优势在' + topStrengths.join('、') + '，后续重点提升' + topWeaknesses.join('、') + '。';
  const improvementPlan = '接下来 2 周保持每周 2–3 场训练，重点练习' + SKILL_CN[pick(['active_questioning', 'emotion_naming', 'paraphrase', 'structure_linking'])] + '；每次训练后查看评语与证据，下一场有意识复用改写示范。';

  dbx.user_profile.insertOne({
    _id: 'profile-u' + u.id,
    userId: Long.fromNumber(u.id),
    displayName: u.nickname,
    avatar: '',
    biography: u.bio,
    status: pick(['正在读《三体》', '正在读《活着》', '在读《小王子》', '周末泡图书馆', '慢慢读，慢慢想']),
    personality: pick(PERSONALITIES),
    interests: [pick(['科幻', '文学', '历史']), pick(['咖啡', '摄影', '徒步', '电影']), '阅读'].filter(function (v, i, a) { return a.indexOf(v) === i; }),
    labels: [level + '读者', '书友'],
    avgClarity: avgClarity, avgLogicality: avgLogicality, avgEmpathyListening: avgEmpathy,
    avgInteractivity: avgInter, avgRelaxation: avgRelax,
    overallScore: overallScore,
    scoreHistory: scoreHistory,
    assessment: assessment,
    topStrengths: topStrengths,
    topWeaknesses: topWeaknesses,
    improvementPlan: improvementPlan,
    weeklyGoals: ['完成 2 场情景模拟并认真看评语', '每天读书 20 分钟', '在真实对话中主动提问 1 次'],
    weeklyGoalsStatus: [n >= 5, n >= 8, rnd() < 0.6],
    weeklyGoalSubmissions: [],
    totalSessions: n,
    subSkillAverages: subSkillAverages,
    subSkillSampleCount: subSkillSampleCount,
    badges: badges,
    streakDays: best,
    bestStreak: best,
    lastActiveDate: lastActiveDate,
    lastUpdated: new Date(lastMs + 60000),
    _class: 'com.backend.document.UserProfileDocument'
  });

  summary.push({ id: u.id, username: u.username, nickname: u.nickname, sessions: n, score: overallScore, regDaysAgo: u.regDaysAgo, activeDaysAgo: u.lastDaysAgo, contacts: contactCount });
});


// 对齐用户自增序列
const maxId = Math.max.apply(null, ids);
const ctr = dbx.counters.findOne({ _id: 'user_account' });
const seq = Math.max(ctr && ctr.seq ? ctr.seq : 0, maxId);
dbx.counters.updateOne({ _id: 'user_account' }, { $set: { seq: seq } }, { upsert: true });

print('=== seeded users ===');
summary.forEach(function (s) { print(JSON.stringify(s)); });
print('counts: accounts=' + dbx.user_account.countDocuments() + ', profiles=' + dbx.user_profile.countDocuments() + ', conversations=' + dbx.conversation.countDocuments() + ', contacts=' + dbx.contacts.countDocuments() + ', counterSeq=' + seq);
