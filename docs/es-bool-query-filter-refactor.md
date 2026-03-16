# `getBoolQueryBuilder` 改为走 `filter` 版本

```java
private BoolQueryBuilder getBoolQueryBuilder(ContentWikiEsQueryDTO dto, Boolean isAdmin) {
    BoolQueryBuilder boolQueryBuilder = QueryBuilders.boolQuery();

    if (!Boolean.TRUE.equals(isAdmin)) {
        boolQueryBuilder.filter(QueryBuilders.termQuery("status", 2));
    }

//    if (dto.getSortBy() != null) {
//        if ("pv".equals(dto.getSortBy())) {
//            boolQueryBuilder.filter(QueryBuilders.existsQuery("pv"));
//        } else if ("createTime".equals(dto.getSortBy())) {
//            boolQueryBuilder.filter(QueryBuilders.existsQuery("createTime"));
//        }
//    }

    if (StrUtil.isNotBlank(dto.getKeyword())) {
        boolQueryBuilder.filter(
                QueryBuilders.multiMatchQuery(dto.getKeyword())
                        .field("title", 7)
                        .field("description", 1.5F)
                        .field("content", 1.5F)
        );
    }

    if (Boolean.TRUE.equals(isAdmin) && dto.getStatus() != null) {
        boolQueryBuilder.filter(QueryBuilders.termQuery("status", dto.getStatus()));
    }

    if (StrUtil.isNotBlank(dto.getTitle())) {
        boolQueryBuilder.filter(QueryBuilders.matchPhraseQuery("title", dto.getTitle()));
    }

    if (dto.getSubType() != null) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("subType", Arrays.asList(dto.getSubType())));
    }

    if (dto.getGenerationMethod() != null) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("generationMethod", Arrays.asList(dto.getGenerationMethod())));
    }

    if (dto.getTopicId() != null) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("topicIdList", Arrays.asList(dto.getTopicId())));
    }

    if (dto.getTagId() != null) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("tagIdList", Arrays.asList(dto.getTagId())));
    }

    if (dto.getId() != null) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("id", Arrays.asList(dto.getId())));
    }

    if (CollUtil.isNotEmpty(dto.getTopicIdList())) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("topicIdList", dto.getTopicIdList()));
    }

    if (CollUtil.isNotEmpty(dto.getIdList())) {
        boolQueryBuilder.filter(QueryBuilders.termsQuery("id", dto.getIdList()));
    }

    if (dto.getFilterContentId() != null) {
        boolQueryBuilder.mustNot(QueryBuilders.termQuery("id", dto.getFilterContentId()));
    }

    if (dto.getMinCreateTime() != null && dto.getMaxCreateTime() != null) {
        String start = dto.getMinCreateTime().format(FORMATTER);
        String end = dto.getMaxCreateTime().format(FORMATTER);
        RangeQueryBuilder timeQuery = QueryBuilders.rangeQuery("createTime");
        timeQuery.gte(start);
        timeQuery.lte(end);
        timeQuery.format("yyyy-MM-dd'T'HH:mm:ss");
        boolQueryBuilder.filter(timeQuery);
    }

    return boolQueryBuilder;
}
```

## 本次变更点

- `must(termQuery(status))` -> `filter(termQuery(status))`
- `must(termQuery(admin status))` -> `filter(termQuery(admin status))`
- `must(matchPhraseQuery(title))` -> `filter(matchPhraseQuery(title))`
- 注释里的 `existsQuery` 也同步改为 `filter`（便于后续启用）
- `mustNot` 保持不变（排除条件）

