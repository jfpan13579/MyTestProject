# MyTestProject
my test project

## Java MySQL 地址表查询并批量更新（可直接 main 执行）

### 1) 环境变量（示例）

```bash
export DB_URL='jdbc:mysql://127.0.0.1:3306/test?useSSL=false&serverTimezone=UTC&characterEncoding=UTF-8&rewriteBatchedStatements=true'
export DB_USER='root'
export DB_PASSWORD='root'
export ADDRESS_TABLE='address'
export QUERY_LIMIT='1000'
export BATCH_SIZE='200'
```

### 2) 一条命令执行

```bash
mvn -q -DskipTests exec:java -Dexec.mainClass=com.example.mysql.AddressBatchUpdater
```

### 3) 表结构字段要求

示例代码默认读取并更新以下字段，请确保表中存在：

- `id` (主键)
- `province`
- `city`
- `district`
- `detail_address`
- `full_address`（更新目标字段）
- `updated_at`（更新为 `NOW()`）
