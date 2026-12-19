# XFC1 Insights API

本地独立后端仓库。Java 21、Spring Boot 4.2.1、Maven 3.9、Node.js、Docker Compose。仅用于合成数据，在本机回环地址运行，无登录。

## 首次启动

在本仓库根目录执行。仅首次运行 init.cjs，已存在 dev/.env 时脚本会拒绝覆盖。保留此文件供已有卷使用，禁止提交。

```sh
node dev/init.cjs
docker compose -f dev/docker-compose.yml up -d --wait
mvn package
java -jar target/insights-api-0.1.0-SNAPSHOT.jar
```

Windows 可用 dev\\mvn21.cmd package。默认 local 配置从 dev/.env 读取应用凭证。Oracle Free 1521 使用 FREEPDB1，SYS 初始化无登录的 XFC_DATA，XFC_READER 只允许创建会话和查询指定表及视图。PostgreSQL 5432 使用 insights 库，pgvector 由初始化脚本启用，Flyway 管理 app schema 和三个演示用户。模拟身份仅供展示。

## 演示与验收

启动同级前端 npm run dev，进入 http://127.0.0.1:5173/#Settings 的 Local FX data。选择货币对并点击 Query API。前端通过 Vite 代理调用 POST /api/v1/queries，示例请求为 `{"pair":"EURUSD","sessions":5}`。支持 2 至 60 个观测点，变化为末值减首值。接口文档见 http://127.0.0.1:8080/openapi.json ，健康检查见 /actuator/health。

在 dev 下执行 docker compose restart，待 docker compose ps 显示 healthy 后重查。两库各用独立命名卷，docker compose down 保留卷。仅在空卷执行初始化。用 XFC_READER 执行以下 SQL 验证写入被拒绝，即便权限意外放开也不会修改记录。

```sql
update xfc_data.agreement set mpor_days=10 where 1=0;
```

本机空卷及重启后均核对通过。20 个交易对手、50 份协议、150 笔抵押品、180 个有效汇率点，重复及修订按最新非空版本去重。写入返回 ORA-41900。三名模拟用户及 Flyway 安装时间保持不变。五日结果见 dev/samples/expected.csv，截止 2026-03-27。样本使用固定常数 42，不依赖外部数据或 EOD 调度。

dev/samples 另含 Excel XML、离线 RSS、研究摘要。dev/performance.sql 仅供按需扩容，在 FREEPDB1 以 SYS 用 SQL*Plus 执行 @performance.sql 1 或 @performance.sql 10，创建独立百万或千万行表。默认不运行。
