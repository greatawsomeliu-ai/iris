# Publish to GitHub (while keeping Gitee)

当前 `origin` 指向 Gitee。开源到 GitHub 时建议：

1. **仓库内容已脱敏**（无真实 IP / 口令）；真实口令只放在服务器 `.env` 与 Nacos。
2. **不要把含密码的旧 Gitee 历史推到 GitHub**，使用 orphan 干净首提交。
3. Gitee 可继续作私有备份；两边历史可以不同。

## 步骤

```powershell
cd D:\IRIS

# 添加 GitHub 远程（换成你的仓库地址）
git remote add github https://github.com/<USER>/<REPO>.git

# 基于当前工作区做干净首提交分支
git checkout --orphan public-main
git add -A
git status   # 确认没有 .env、jars、密码
git commit -m "Initial public release of IRIS"

# 推到 GitHub 默认分支
git push -u github public-main:main

# 回到日常开发分支（继续连 Gitee）
git checkout master
```

之后日常：

```powershell
git push origin master      # Gitee
# 需要同步开源时再 cherry-pick / merge 到 public-main 后 push github
```

首次推送前在 GitHub 仓库 Settings 里确认默认分支为 `main`。
