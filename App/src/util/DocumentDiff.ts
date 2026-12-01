import type { Descendant } from "slate";

type BlockGroup = { kind: "unchanged" | "removed" | "added"; blocks: Descendant[] };

export function diffDocument(before: Descendant[], after: Descendant[]): BlockGroup[] {
  const left = before.map((node) => JSON.stringify(node));
  const right = after.map((node) => JSON.stringify(node));
  let start = 0;
  while (start < left.length && start < right.length && left[start] === right[start]) start++;
  let oldEnd = left.length;
  let newEnd = right.length;
  while (oldEnd > start && newEnd > start && left[oldEnd - 1] === right[newEnd - 1]) {
    oldEnd--;
    newEnd--;
  }

  const groups: BlockGroup[] = [];
  function append(kind: BlockGroup["kind"], blocks: Descendant[]) {
    if (!blocks.length) return;
    const previous = groups.at(-1);
    if (previous?.kind === kind) {
      for (const block of blocks) previous.blocks.push(block);
    } else groups.push({ kind, blocks });
  }

  append("unchanged", before.slice(0, start));
  const oldSize = oldEnd - start;
  const newSize = newEnd - start;
  const stride = newSize + 1;
  const cells = (oldSize + 1) * stride;
  // Bound memory and CPU for documents with large replaced sections.
  if (oldSize && newSize && cells <= 2_000_000) {
    const lengths = new Uint32Array(cells);
    for (let i = oldSize - 1; i >= 0; i--) {
      for (let j = newSize - 1; j >= 0; j--) {
        const offset = i * stride + j;
        lengths[offset] = left[start + i] === right[start + j] ? 1 + lengths[offset + stride + 1]
          : Math.max(lengths[offset + stride], lengths[offset + 1]);
      }
    }
    let i = 0;
    let j = 0;
    while (i < oldSize && j < newSize) {
      if (left[start + i] === right[start + j]) {
        append("unchanged", [before[start + i++]]);
        j++;
      } else if (lengths[(i + 1) * stride + j] >= lengths[i * stride + j + 1]) {
        append("removed", [before[start + i++]]);
      } else append("added", [after[start + j++]]);
    }
    append("removed", before.slice(start + i, oldEnd));
    append("added", after.slice(start + j, newEnd));
  } else {
    append("removed", before.slice(start, oldEnd));
    append("added", after.slice(start, newEnd));
  }
  append("unchanged", before.slice(oldEnd));
  return groups;
}
