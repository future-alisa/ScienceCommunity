"use client";

import { Alert, Button, Input, Popconfirm, Segmented, Space, Spin, Tag, message } from "antd";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useContext, useEffect, useMemo, useRef, useState } from "react";
import type { Descendant } from "slate";
import { DocumentWorkspace } from "@/components/document-editor/workspace";
import DocumentReader from "@/components/document-reader";
import { diffDocument, splitDocumentDiff } from "@/util/DocumentDiff";
import { MyEditor } from "@/components/richtext-editor";
import { UserContext } from "@/context/UserContext";
import DocumentProposalService, { ProposalDetail, proposalLabels } from "@/services/DocumentProposalService";
import { emptyDocument, parseDocument } from "@/util/DocumentContent";
import styles from "./proposal.module.css";

export default function Page() {
  const { proposalId } = useParams<{ proposalId: string }>();
  const user = useContext(UserContext);
  const [detail, setDetail] = useState<ProposalDetail>();
  const [base, setBase] = useState<Descendant[]>(emptyDocument);
  const [value, setValue] = useState<Descendant[]>(emptyDocument);
  const [summary, setSummary] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState("");
  const [sourceError, setSourceError] = useState("");
  const [busy, setBusy] = useState(false);
  const reviewViews = useRef<HTMLDivElement>(null);
  const [layout, setLayout] = useState<"unified" | "split">("unified");
  const [expanded, setExpanded] = useState<number[]>([]);
  const [view, setView] = useState<"changes" | "preview">("changes");
  const groups = useMemo(() => detail && !detail.canEdit ? diffDocument(base, value) : [], [base, detail, value]);

  const splitRows = useMemo(() => layout === "split" ? splitDocumentDiff(groups) : [], [groups, layout]);

  useEffect(() => {
    let active = true;
    setDetail(undefined);
    setError("");
    setNote("");
    setSourceError("");
    setView("changes");
    setExpanded([]);
    DocumentProposalService.detail(proposalId).then((data) => {
      if (!active) return;
      setBase(parseDocument(data.baseContent));
      setValue(parseDocument(data.proposedContent));
      setSummary(data.proposal.summary);
      setDetail(data);
    }).catch((reason) => {
      if (active) setError(reason instanceof Error ? reason.message : "提案加载失败");
    });
    return () => { active = false; };
  }, [proposalId, user]);

  async function save(submit: boolean) {
    if (!detail || busy || sourceError) return;
    setBusy(true);
    try {
      const content = JSON.stringify(parseDocument(JSON.stringify(value)));
      const next = await DocumentProposalService.save(proposalId, { revision: detail.proposal.revision, content, summary, submit });
      setDetail(next);
      setSummary(next.proposal.summary);
      message.success(submit ? "已提交审阅" : "草稿已保存");
    } catch (reason) { message.error(reason instanceof Error ? reason.message : "提案保存失败"); }
    finally { setBusy(false); }
  }

  async function review(action: "merge" | "return" | "close") {
    if (!detail || busy || (action === "merge" && (view !== "preview" || detail.outdated))) return;
    setBusy(true);
    try {
      const next = await DocumentProposalService.review(proposalId, { revision: detail.proposal.revision, action, note });
      setDetail(next);
      setNote("");
      message.success(proposalLabels[next.proposal.status]);
    } catch (reason) { message.error(reason instanceof Error ? reason.message : "审阅操作失败"); }
    finally { setBusy(false); }
  }

  if (error) return <Alert type="error" showIcon message={error} />;
  if (!detail) return <Spin />;
  const row = detail.proposal;
  const added = groups.reduce((count, group) => count + (group.kind === "added" ? group.blocks.length : 0), 0);
  const removed = groups.reduce((count, group) => count + (group.kind === "removed" ? group.blocks.length : 0), 0);
  const originalUrl = `/community/${row.communityId}/document/${row.documentId}`;
  function renderContext(blocks: Descendant[], index: number) {
    return <details key={index} className={styles.context} open={expanded.includes(index)} onToggle={(event) => {
      const open = event.currentTarget.open;
      setExpanded((current) => current.includes(index) === open ? current
        : open ? [...current, index] : current.filter((item) => item !== index));
    }}>
      <summary>展开 {blocks.length} 个未修改的内容块</summary>
      {expanded.includes(index) && <MyEditor initialValue={blocks} readOnly />}
    </details>;
  }

  return <section className={styles.page}>
    <Space wrap><Link href={originalUrl}>返回原文</Link><Link href={`${originalUrl}/proposals`}>全部提案</Link></Space>
    <h1>{row.documentName} · 修改提案</h1>
    <Tag>{proposalLabels[row.status]}</Tag>
    {row.reviewNote && <Alert showIcon message="审阅意见" description={row.reviewNote} />}
    {detail.outdated && (detail.canEdit || row.status === "submitted") && <Alert showIcon type="warning"
      message="原文版本已更新"
      description="可继续保存此草稿。提交或合并前，请从最新原文创建新副本并迁移修改。" />}
    {detail.canEdit ? <>
      <label htmlFor="proposal-summary">修改说明</label>
      <Input.TextArea id="proposal-summary" value={summary} onChange={(event) => setSummary(event.target.value)}
        maxLength={255} showCount disabled={busy} placeholder="说明改了什么，以及参考来源" />
      <DocumentWorkspace key={proposalId} communityId={row.communityId} documentId={row.documentId}
        value={value} onChange={setValue} onError={setSourceError} disabled={busy} />
      <Space wrap>
        <Button onClick={() => save(false)} loading={busy} disabled={!!sourceError}>保存草稿</Button>
        <Button type="primary" onClick={() => save(true)} loading={busy}
          disabled={!!sourceError || !summary.trim() || detail.outdated}>提交审阅</Button>
      </Space>
    </> : <>
      {row.summary && <p>{row.summary}</p>}
      <div ref={reviewViews} className={styles.viewSwitcher}><Space wrap>
        <Segmented<"changes" | "preview"> aria-label="提案审阅视图" value={view} onChange={setView}
          options={[{ label: "查看改动", value: "changes" }, { label: row.status === "merged" ? "已合并版本" : "预览合并结果", value: "preview" }]} />
        {view === "changes" && <>
          <Segmented<"unified" | "split"> aria-label="差异排列方式" value={layout}
            onChange={(next) => { setExpanded([]); setLayout(next); }}
            options={[{ label: "统一视图", value: "unified" }, { label: "左右对照", value: "split" }]} />
          <span className={styles.muted}>新增 {added} 块，删除 {removed} 块</span>
        </>}
      </Space></div>
      {view === "changes" ? <section className={styles.diff} aria-label="正文差异">
        {added + removed === 0 && <p>正文没有差异。</p>}
        {layout === "unified" ? groups.map((group, index) => group.kind === "unchanged"
          ? renderContext(group.blocks, index)
          : <section key={index} className={styles[group.kind]}>
            <h2>{group.kind === "added" ? "＋ 新增内容" : "− 删除内容"}</h2>
            <MyEditor initialValue={group.blocks} readOnly />
          </section>) : <div className={styles.splitScroll} role="region" aria-label="左右差异对照" tabIndex={0}>
          <div className={styles.splitDiff}>
            <div className={styles.splitRow}><h2>修改前</h2><h2>修改后</h2></div>
            {splitRows.map((row, index) => row.kind === "unchanged" ? renderContext(row.blocks, index) : (
              <div key={index} className={styles.splitRow}>
                <section className={row.before.length ? styles.removed : styles.emptySide} aria-label="删除内容">
                  {row.before.length ? <MyEditor initialValue={row.before} readOnly /> : <span>—</span>}
                </section>
                <section className={row.after.length ? styles.added : styles.emptySide} aria-label="新增内容">
                  {row.after.length ? <MyEditor initialValue={row.after} readOnly /> : <span>—</span>}
                </section>
              </div>
            ))}
          </div>
        </div>}
      </section> : <article className={styles.preview} aria-label="合并后正文预览">
        <h2>{row.documentName}</h2>
        <DocumentReader value={value} wide />
      </article>}
      {detail.canReview && <>
        <label htmlFor="proposal-review-note">审阅意见</label>
        <Input.TextArea id="proposal-review-note" value={note} onChange={(event) => setNote(event.target.value)} maxLength={500} showCount disabled={busy} />
        <Space wrap>
          {view === "changes" && <Button type="primary" disabled={busy || detail.outdated}
            onClick={() => { setView("preview"); reviewViews.current?.scrollIntoView({ block: "start" }); }}>先预览合并结果</Button>}
          {view === "preview" && <Popconfirm title="确认将整条提案合并到公开原文？" onConfirm={() => review("merge")} disabled={busy || detail.outdated}>
            <Button type="primary" loading={busy} disabled={detail.outdated}>合并修改</Button>
          </Popconfirm>}
          <Button onClick={() => review("return")} disabled={busy || !note.trim()}>退回修改</Button>
          <Popconfirm title="关闭这条修改提案？" onConfirm={() => review("close")} disabled={busy}>
            <Button disabled={busy}>关闭提案</Button>
          </Popconfirm>
        </Space>
      </>}
    </>}
  </section>;
}
