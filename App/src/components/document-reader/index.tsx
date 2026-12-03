"use client";
import { type ReactElement, useRef, useState } from "react";
import { Descendant, Node } from "slate";
import { MyEditor } from "@/components/richtext-editor";
import styles from "./reader.module.css";

type Chapter = {
  index: number;
  level: number;
  title: string;
  children: Chapter[];
};

function chapterOutline(value: Descendant[]) {
  const chapters: Chapter[] = [];
  const parents: Chapter[] = [];
  let index = 0;
  for (const node of value) {
    if (!("type" in node) || node.type !== "heading") continue;
    const chapter: Chapter = {
      index: index++,
      level: node.level,
      title: Node.string(node) || "未命名章节",
      children: [],
    };
    while (parents.length && parents[parents.length - 1].level >= chapter.level) {
      parents.pop();
    }
    const siblings = parents[parents.length - 1]?.children ?? chapters;
    siblings.push(chapter);
    parents.push(chapter);
  }
  return { chapters, count: index };
}

export default function DocumentReader({ value, wide = false }: { value: Descendant[]; wide?: boolean }) {
  const root = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState(0);
  const { chapters, count } = chapterOutline(value);
  function openChapter(index: number) {
    const heading = root.current?.querySelector("[data-slate-editor]")?.querySelectorAll(":scope > h1, :scope > h2, :scope > h3, :scope > h4, :scope > h5, :scope > h6")[index];
    if (!heading) return;
    setActive(index);
    heading.scrollIntoView({ behavior: "smooth", block: "start" });
  }
  function renderChapters(items: Chapter[]): ReactElement {
    return <ul>
      {items.map(({ index, title, children }) => <li key={index}>
        <button type="button" aria-current={active === index ? "location" : undefined} onClick={() => openChapter(index)}>
          {title}
        </button>
        {children.length > 0 && renderChapters(children)}
      </li>)}
    </ul>;
  }

  return <div className={wide ? `${styles.layout} ${styles.wide}` : styles.layout}>
    {count > 1 && <nav aria-label="章节目录" className={styles.toc}>
      <h2>章节目录</h2>
      {renderChapters(chapters)}
    </nav>}
    <div className={styles.body} ref={root}><MyEditor initialValue={value} readOnly /></div>
  </div>;
}
