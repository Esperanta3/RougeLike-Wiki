<template>
  <div>
    <h2 class="wiki-page-title">个人中心</h2>
    <p class="wiki-page-desc">贡献分来自审核通过的修改申请，头衔会随分数自动变化。</p>

    <el-row :gutter="16">
      <el-col :xs="24" :md="9">
        <div class="wiki-panel profile-card">
          <el-avatar :size="64" :src="user?.avatar || undefined">
            {{ (user?.nickname || user?.username || '?').slice(0, 1) }}
          </el-avatar>
          <div class="profile-name">{{ user?.nickname || user?.username }}</div>
          <el-tag :type="user?.role === 'ADMIN' ? 'danger' : 'info'" size="small" effect="plain" class="role-tag">
            {{ user?.role === 'ADMIN' ? '管理员' : '记录员' }}
          </el-tag>
          <div class="profile-title">{{ user?.title }}</div>

          <el-divider />

          <div class="score-row">
            <div>
              <div class="score-value">{{ user?.contributionScore ?? 0 }}</div>
              <div class="score-label">贡献分</div>
            </div>
            <div>
              <div class="score-value">{{ user?.approvedCount ?? 0 }}</div>
              <div class="score-label">通过</div>
            </div>
            <div>
              <div class="score-value">{{ user?.rejectedCount ?? 0 }}</div>
              <div class="score-label">驳回</div>
            </div>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :md="15">
        <div class="wiki-panel">
          <p class="detail-section-title" style="margin-top: 0">编辑资料</p>
          <el-form :model="form" label-width="70px">
            <el-form-item label="昵称">
              <el-input v-model="form.nickname" maxlength="20" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="form.email" />
            </el-form-item>
            <el-form-item label="简介">
              <el-input v-model="form.bio" type="textarea" :rows="3" maxlength="200" show-word-limit />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="save">保存</el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { profileApi } from '@/api'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const user = ref(null)
const saving = ref(false)
const form = reactive({ nickname: '', email: '', bio: '' })

onMounted(load)

async function load() {
  const { data } = await profileApi.get()
  user.value = data
  form.nickname = data.nickname || ''
  form.email = data.email || ''
  form.bio = data.bio || ''
  userStore.setUser(data)
}

async function save() {
  saving.value = true
  try {
    const { data } = await profileApi.update(form)
    user.value = data
    userStore.setUser(data)
    ElMessage.success('已保存')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.profile-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.profile-name {
  margin: 12px 0 8px;
  font-size: 17px;
  font-weight: 600;
}

.profile-title {
  margin-top: 10px;
  font-size: 13px;
  color: var(--wiki-text-muted);
}

.score-row {
  display: flex;
  justify-content: space-around;
  width: 100%;
}

.score-value {
  font-size: 20px;
  font-weight: 700;
}

.score-label {
  font-size: 12px;
  color: var(--wiki-text-muted);
  margin-top: 2px;
}
</style>
