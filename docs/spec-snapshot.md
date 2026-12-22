# Snapshot lookup and change

## Problem

A caller keeps many versions of one keyed map, each differing from the previous one in a few keys, and asks which keys differ between two versions. A `PersistentSnapshot` over an `OrdinalIndex` (see [Persistent snapshot](design-snapshot.md)) answers a lookup and a change in time bounded by the width of an ordinal, shares the unchanged cells between versions, and lists the differing keys without reading the shared cells.

## Steps

A path runs from the root through 32 internal cells, one per ordinal bit from bit 31 down to bit 0, to a leaf holding the key and its entry. A cell has a left and a right child. An internal cell holds no entry. The size of a cell counts the leaves below it.

1. **Lookup of `key`.** Take the ordinal of `key` from the index; without one, return null. From the root, count one visit per cell reached and go left when the current bit is 0 and right otherwise, until a child is absent or all 32 internal cells are passed. Count one more visit for a reached leaf and return its entry.
2. **Change of `key` to `entry`, or to no entry.** Take the ordinal of `key` (registering it for `withEntry`; `withoutEntry` returns this snapshot when the key is unregistered). Rebuild the path from the root: at each cell count one visit, rebuild the child on the side of the current bit, and keep the other child.
   1. At the leaf, keep the old leaf when the old entry and the new one are both absent, or both present and equal under `sameEntry`. Otherwise an absent new entry yields no leaf, and a present one yields a new leaf, which counts one allocation.
   2. An internal cell is kept when both its children are the old ones. It disappears when both are absent. Otherwise a new cell with the rebuilt child and the kept child replaces it and counts one allocation.
   3. When the rebuilt root is the old root, return this snapshot.
3. **Changed keys since `previous`.** Require that both snapshots have the same index. Compare the two roots, then each pair of children, as follows. Return at once for two identical cells, including two absent ones. Otherwise count one visit. A pair holding a leaf is compared by `sameEntry`, with an absent leaf unequal to a present one, and a pair that differs adds the key of its leaf. A pair of internal cells, or of an internal cell and an absent one, compares its left children and then its right children.

## Invariants

- The ordinals of an index are 0, 1, 2, ... in registration order and never change.
- The leaf of an entry lies on the path of its key's ordinal at the same depth in every snapshot of the index, so two cells at one position of two snapshots describe the same key.
- A cell is never modified after its creation. A snapshot reads the cells it was created with, whatever later snapshots do.
- An internal cell has at least one present child, and a snapshot without entries has no root.

## Termination

Every lookup, change and traversal step descends one bit, so a path ends after 33 cells. The traversal recurses at most 33 levels deep.

## Complexity

- A lookup visits at most 33 cells. An absent path ends earlier.
- A change visits 33 cells and allocates at most 33 new cells, one per level of its path, and no other cell. An equal replacement allocates none, and a removal allocates at most 32.
- A changed-key traversal visits only the cells that the two snapshots do not share. Count one visit per pair of cells with different identities, even when the entries compare equal. For u leaf positions with different identities, at most 33u pairs are visited.
- Space for one snapshot beyond the cells it shares is at most 33 cells per change since the snapshot it derives from.
