# Elasticsearch 千万级数据查询优化（Java）

下面给出一版可直接替换的优化思路和代码，重点目标是：**把在线查询控制在 3s 内**，并且支持千万级数据场景。

## 1. 你这段代码的主要瓶颈

1. **深分页使用 `from + size`**  
   当页码很深时，ES 需要先跳过大量文档，复杂度高，百万/千万级会明显变慢。
2. **默认按 `_score` 排序不必要**  
   当前是结构化过滤条件（term/terms），不是全文检索，算分没有收益但会增加开销。
3. **每次命中 10000 后再做 `count`**  
   `count` 在大索引上很贵，会显著拉高 RT。
4. **`must` 可改 `filter`**  
   `filter` 不参与评分，可缓存，性能更稳定。

---

## 2. 可直接替换的分页查询实现

> 说明：  
> - 优先使用 `search_after` 游标翻页。  
> - 只保留浅分页兼容（`from <= 10000`）。  
> - 不再在主查询里做精确 `count`。  
> - 返回下一页游标（最后一条命中的 sortValues）。

```java
private static final int MAX_FROM_WINDOW = 10_000;
private static final int MAX_PAGE_SIZE = 200;
private static final int TRACK_TOTAL_HITS_UP_TO = 10_000;
private static final TimeValue QUERY_TIMEOUT = TimeValue.timeValueMillis(2800);

public PageResult<ContentWikiES> queryWikiESByPage(ContentWikiEsQueryDTO dto) {
    log.info("queryWikiESByPage -> dto:{}", dto);
    PageUtils.processParam(dto);
    checkParams(dto);

    int pageNo = Math.max(dto.getPageNo(), 1);
    int pageSize = Math.max(1, Math.min(dto.getPageSize(), MAX_PAGE_SIZE));

    // 1) 过滤条件尽量走 filter，避免评分
    BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
    if (dto.getStatus() != null) {
        boolQuery.filter(QueryBuilders.termQuery("status", dto.getStatus()));
    }
    if (dto.getId() != null) {
        boolQuery.filter(QueryBuilders.termQuery("id", dto.getId()));
    }
    if (CollUtil.isNotEmpty(dto.getIdList())) {
        boolQuery.filter(QueryBuilders.termsQuery("id", dto.getIdList()));
    }
    if (dto.getFilterContentId() != null) {
        boolQuery.mustNot(QueryBuilders.termQuery("id", dto.getFilterContentId()));
    }

    // 2) 查询源：限制字段、限制 size、限制 totalHits 计算、限制超时
    SearchSourceBuilder source = new SearchSourceBuilder()
            .query(boolQuery)
            .fetchSource(new String[]{"id", "wikiId", "authorName", "topicIdList"}, new String[0])
            .size(pageSize)
            .trackTotalHitsUpTo(TRACK_TOTAL_HITS_UP_TO)
            .timeout(QUERY_TIMEOUT);

    // 3) 稳定排序：业务排序字段 + id 作为 tie-breaker
    String sortBy = StrUtil.isNotBlank(dto.getSortBy()) ? dto.getSortBy() : "id";
    source.sort(SortBuilders.fieldSort(sortBy).order(SortOrder.DESC));
    if (!"id".equals(sortBy)) {
        source.sort(SortBuilders.fieldSort("id").order(SortOrder.DESC));
    }

    // 4) 优先使用 search_after，from 仅兼容浅分页
    Object[] searchAfter = dto.getSearchAfter();
    if (ArrayUtil.isNotEmpty(searchAfter)) {
        source.searchAfter(searchAfter);
    } else {
        int from = (pageNo - 1) * pageSize;
        if (from + pageSize > MAX_FROM_WINDOW) {
            throw new IllegalArgumentException("深分页请使用 searchAfter 游标翻页");
        }
        source.from(from);
    }

    SearchRequest request = new SearchRequest(EsIndexConstants.CONTENT_WIKI);
    request.source(source);

    try {
        SearchResponse response = esRestClientComponent.getClient().search(request, RequestOptions.DEFAULT);
        if (!RestStatus.OK.equals(response.status())) {
            log.warn("ES search status not OK: {}", response.status());
            return PageResult.empty();
        }

        SearchHits hits = response.getHits();
        SearchHit[] hitArray = hits.getHits();
        if (hitArray == null || hitArray.length == 0) {
            return PageResult.empty();
        }

        List<ContentWikiES> esList = new ArrayList<>(hitArray.length);
        for (SearchHit hit : hitArray) {
            esList.add(JSON.parseObject(hit.getSourceRef().utf8ToString(), ContentWikiES.class));
        }

        PageResult<ContentWikiES> result = new PageResult<>();
        result.setList(esList);

        // total 可能是 ">=10000" 的近似值，不再触发慢 count
        TotalHits totalHits = hits.getTotalHits();
        result.setTotal(totalHits == null ? 0L : totalHits.value);

        // 返回下一页游标（很关键）
        result.setSearchAfter(extractNextSearchAfter(hitArray));
        return result;
    } catch (Exception e) {
        log.error("queryWikiESByPage Exception", e);
        return PageResult.empty();
    }
}

private Object[] extractNextSearchAfter(SearchHit[] hitArray) {
    if (hitArray == null || hitArray.length == 0) {
        return null;
    }
    return hitArray[hitArray.length - 1].getSortValues();
}
```

---

## 3. 千万级“全量扫描”建议（强烈推荐改成 PIT + search_after）

在线接口不要做全量扫描；如果是离线任务（导出/同步），用 **PIT + search_after**：

```java
public void scanAll(Consumer<List<ContentWikiES>> consumer) throws IOException {
    OpenPointInTimeRequest openReq = new OpenPointInTimeRequest(EsIndexConstants.CONTENT_WIKI);
    openReq.keepAlive(TimeValue.timeValueMinutes(2));
    OpenPointInTimeResponse openResp = esRestClientComponent.getClient().openPointInTime(openReq, RequestOptions.DEFAULT);
    String pitId = openResp.getPointInTimeId();

    Object[] searchAfter = null;
    try {
        while (true) {
            SearchSourceBuilder source = new SearchSourceBuilder()
                    .size(1000)
                    .trackTotalHits(false)
                    .pointInTimeBuilder(new PointInTimeBuilder(pitId).setKeepAlive("2m"))
                    .sort(SortBuilders.fieldSort("_shard_doc").order(SortOrder.ASC));

            if (searchAfter != null) {
                source.searchAfter(searchAfter);
            }

            SearchRequest req = new SearchRequest();
            req.source(source);
            SearchResponse resp = esRestClientComponent.getClient().search(req, RequestOptions.DEFAULT);

            SearchHit[] hits = resp.getHits().getHits();
            if (hits.length == 0) {
                break;
            }

            List<ContentWikiES> batch = new ArrayList<>(hits.length);
            for (SearchHit hit : hits) {
                batch.add(JSON.parseObject(hit.getSourceRef().utf8ToString(), ContentWikiES.class));
            }
            consumer.accept(batch);

            searchAfter = hits[hits.length - 1].getSortValues();
        }
    } finally {
        ClosePointInTimeRequest closeReq = new ClosePointInTimeRequest(pitId);
        esRestClientComponent.getClient().closePointInTime(closeReq, RequestOptions.DEFAULT);
    }
}
```

---

## 4. 额外建议（索引层）

1. 常用排序字段（如 `id`、`publishTime`）必须是可排序类型（numeric/date/keyword）并开启 `doc_values`。  
2. 若业务主要按固定字段排序，可考虑 `index.sort.*`（写入更慢，查询更快）。  
3. 在线查询与离线扫描拆分：  
   - 在线：小页、游标、低延迟。  
   - 离线：PIT 批处理、并行切片（slice）提高吞吐。

