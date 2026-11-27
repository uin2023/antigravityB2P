<div align="center">

<h1>Bridge2Phone</h1>

<p><strong>PC 上の Antigravity を、ポケットの中に。</strong><br/>リアルタイム双方向同期 · スマホ＆PC 同時承認・選択カード · マルチデバイス対応 · Windows サイレント自動起動</p>

<p>
  <a href="./README.md">English</a> · <a href="./README.zh-CN.md">简体中文</a> · <strong>日本語</strong>
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases"><img src="https://img.shields.io/github/v/release/uin2023/antigravityB2P?label=Release&color=D97757&style=flat-square" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Node.js-22%2B-339933?style=flat-square&logo=nodedotjs&logoColor=white" alt="Node.js 22+" />
  <img src="https://img.shields.io/badge/Platform-Windows%20%2B%20Android-191918?style=flat-square" alt="Platform" />
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases/latest">APK をダウンロード</a>
  · <a href="./dist/Bridge2Phone-pc-plugin-v0.1.0.zip">PC プラグイン</a>
  · <a href="#スクリーンショット">スクリーンショット</a>
  · <a href="#クイックスタート">クイックスタート</a>
  · <a href="#主な機能">主な機能</a>
  · <a href="#使い方ガイド">使い方</a>
  · <a href="#faq">FAQ</a>
</p>

</div>

---

## Bridge2Phone とは？

デスクを離れている間、PC 上の **Antigravity** がコマンド実行の承認待ち、ワークスペース外のファイルアクセス許可、選択式の質問、または実装計画の承認で止まってしまうことがよくあります。

**Bridge2Phone** はローカル LAN 経由で PC の Antigravity を Android スマートフォンに拡張します：
- **同じ会話をそのまま継続** — 履歴同期、Markdown、シンタックスハイライト付きコードブロック、GFM テーブル、LaTeX、折りたたみ可能な思考プロセス＆ツール呼び出し、Artifact ビューアをすべてサポートし、重複スレッドを作らずに会話を続けられます。
- **ネイティブ承認・選択カード** — スマホから直接コマンド承認・選択回答・実装計画の全文確認と承認が可能。Antigravity 内蔵サイドカーパネルおよびローカル Web パネルともリアルタイムに同期します。

---

## スクリーンショット

### 双方向承認 · 選択質問 · 実装計画レビュー

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/approval-permission.png" alt="コマンド・ファイル承認カード" width="100%" /><br/>
      <sub><b>コマンド / ファイル承認</b><br/>拒否 · 常に許可 · 許可 · PC へ渡す</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-question.png" alt="選択式質問カード" width="100%" /><br/>
      <sub><b>選択式質問カード</b><br/>単一/複数選択 · 推奨バッジ · 自由入力</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-plan.png" alt="実装計画承認カード" width="100%" /><br/>
      <sub><b>実装計画レビュー</b><br/>全文表示 · 修正依頼 · 承認して実行</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/plan-reader.png" alt="計画 Markdown リーダー" width="100%" /><br/>
      <sub><b>計画 Markdown リーダー</b><br/>ボトムシートで全文を快適に閲覧</sub>
    </td>
  </tr>
</table>

### モデル選択 · 履歴＆クォータ · マルチデバイス · ファイル管理

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/chat-models.png" alt="モデルとオーケストレーター選択" width="100%" /><br/>
      <sub><b>モデル＆オーケストレーター</b><br/>Gemini / Orchestrator (Neon/Carbon/Argon)</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/drawer-quota.png" alt="履歴同期とクォータ表示" width="100%" /><br/>
      <sub><b>履歴同期＆トークン残量</b><br/>検索・ピン留め・お気に入り・更新タイマー</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/devices-manager.png" alt="マルチデバイス管理" width="100%" /><br/>
      <sub><b>複数 PC・スマホ管理</b><br/>ホスト切り替え＆接続デバイスの切断</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/workspace-explorer.png" alt="リモート PC ファイル管理" width="100%" /><br/>
      <sub><b>リモート PC ファイル管理</b><br/>ドライブ閲覧・フォルダ作成・ワークスペース作成</sub>
    </td>
  </tr>
</table>

---

## クイックスタート

### `1` · PC プラグインのインストールと自動起動の有効化

Windows に **Node.js 22+** がインストールされていることを確認し、PowerShell で以下を実行します（管理者権限不要）：

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
```

これにより以下が自動設定されます：
- Antigravity プラグイン（`PreToolUse` Hook および内蔵サイドカーパネル）のインストール
- Windows サイレント自動起動ショートカットの登録（コンソールウィンドウ非表示）
- バックグラウンドブリッジサーバー（`127.0.0.1:8765`）の即時起動

### `2` · APK をインストールして QR コードでペアリング

1. [GitHub Releases](https://github.com/uin2023/antigravityB2P/releases/latest) から `Bridge2Phone-v0.1.0.apk` をダウンロードしてインストールします。
2. PC ブラウザで **[http://127.0.0.1:8765](http://127.0.0.1:8765)** を開きます（または Antigravity 再起動後、右ペインの **`+`** メニューから **Bridge2Phone** を開きます）。
3. スマホと PC を同じ LAN / Wi-Fi に接続し、アプリで **QR スキャン** をタップしてペアリングします。

### `3` · どこからでもチャット＆承認

- 既存の会話を開いてそのまま返信でき（`SendUserCascadeMessage` 使用）、コマンド承認や選択肢、計画レビューもスマホまたは PC パネルのどちらからでも即時処理できます。

---

## 主な機能

- **フルデュプレックス同期**：WebSocket によるリアルタイムストリーミング、思考プロセス、ツール呼び出しカード、コードコピー、GFM テーブル、LaTeX、コンテキスト使用率リング。
- **6 種類の承認・インタラクティブフロー対応**：`run_command`、`write_file`、`edit_file`、`delete_file`、`ask_question`、`plan_review`。
- **マルチデバイス対応**：Android 側で複数 PC ホストを保存・切り替え、PC 側で複数台のスマホ同時接続およびリモート切断に対応。
- **ローカル履歴フォールバック＆自動リンク**：Antigravity 起動前でもローカルの `brain/` 履歴を読み込み、Antigravity 起動後に認証情報を自動リンクします。
- **Editorial Clay デュアルテーマ**：ライト（`#FAF9F5`）/ ダーク（`#141413`）、テラコッタアクセント（`#B5552F` / `#D97757`）、3書体タイポグラフィ（`Serif` / `Sans` / `Mono`）、`1.5dp` ストロークアイコン、デボックス化されたリスト表示。

---

## 使い方ガイド

```powershell
# バックグラウンドログの確認
Get-Content "$env:USERPROFILE\.bridge2phone\bridge-server.log" -Tail 50 -Wait

# 自動起動の解除とバックグラウンドサーバーの停止
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1
```

---

## FAQ

<details>
<summary><b>1. QR スキャン後に接続できない場合は？</b></summary>

- スマホと PC が同じ LAN サブネット上にあるか確認してください（ゲスト Wi-Fi の AP 分離をオフに）。
- PC コントロールパネル（`http://127.0.0.1:8765`）で正しい LAN IP アダプタを選択してください。
- Windows ファイアウォールで Node.js のポート `8765` 受信を許可してください。

</details>
