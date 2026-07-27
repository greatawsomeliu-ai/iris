<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const username = computed(() => auth.user?.username || '用户')
</script>

<template>
  <div class="dashboard-shell">
    <el-container class="dashboard-layout">
      <el-aside class="sidebar" width="248px">
        <div class="sidebar-brand">
          <el-avatar :size="42">I</el-avatar>
          <div>
            <strong>IRIS</strong>
            <p>智能审核平台</p>
          </div>
        </div>

        <el-menu default-active="home" class="sidebar-menu">
          <el-menu-item index="home">控制台</el-menu-item>
          <el-menu-item index="auth">认证管理</el-menu-item>
          <el-menu-item index="system">系统管理</el-menu-item>
          <el-menu-item index="document">我的文档</el-menu-item>
        </el-menu>
      </el-aside>

      <el-container>
        <el-header class="topbar">
          <div class="topbar-left">
            <el-breadcrumb separator="/">
              <el-breadcrumb-item>首页</el-breadcrumb-item>
              <el-breadcrumb-item>控制台</el-breadcrumb-item>
            </el-breadcrumb>
          </div>

          <div class="topbar-right">
            <el-badge is-dot class="notice-badge">
              <el-button circle plain>
                <span>i</span>
              </el-button>
            </el-badge>
            <el-dropdown>
              <span class="user-trigger">
                <el-avatar :size="32">{{ username.slice(0, 1) }}</el-avatar>
                <span>{{ username }}</span>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="auth.logout()">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </el-header>

        <el-main class="dashboard-main">
          <section class="overview-card">
            <div>
              <p class="eyebrow">Welcome Back</p>
              <h1>欢迎，{{ username }}</h1>
              <p class="subtext">这是你的工作台首页，后续业务模块会按这里的风格统一展开。</p>
            </div>
            <el-tag type="success" effect="light">已登录</el-tag>
          </section>

          <section class="stat-grid">
            <el-card shadow="never" class="stat-card">
              <p>用户名</p>
              <strong>{{ auth.user?.username || '-' }}</strong>
            </el-card>
            <el-card shadow="never" class="stat-card">
              <p>角色</p>
              <strong>{{ auth.user?.roles?.join('、') || '待加载' }}</strong>
            </el-card>
            <el-card shadow="never" class="stat-card">
              <p>权限数</p>
              <strong>{{ auth.user?.permissions?.length || 0 }}</strong>
            </el-card>
            <el-card shadow="never" class="stat-card">
              <p>登录状态</p>
              <strong>{{ auth.isLoggedIn ? '正常' : '异常' }}</strong>
            </el-card>
          </section>

          <el-card shadow="never" class="detail-card">
            <template #header>
              <div class="card-header">
                <span>当前用户信息</span>
              </div>
            </template>

            <el-descriptions :column="2" border>
              <el-descriptions-item label="用户昵称">{{ auth.user?.nickname || '-' }}</el-descriptions-item>
              <el-descriptions-item label="用户账号">{{ auth.user?.username || '-' }}</el-descriptions-item>
              <el-descriptions-item label="角色列表">{{ auth.user?.roles?.join('、') || '-' }}</el-descriptions-item>
              <el-descriptions-item label="权限列表">{{ auth.user?.permissions?.join('、') || '-' }}</el-descriptions-item>
            </el-descriptions>
          </el-card>
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>
