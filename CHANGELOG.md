# Changelog

Each pull request adds its own bullets at the top of **Unreleased**, written for players. When a merge lands, the Discord message shows only the bullets that pull request added.

Push a version tag to publish. Alpha and beta releases use only **Unreleased**. Stable releases include those new notes under the tagged version, followed by every alpha/beta section since the previous stable release, newest first. The same notes go to CurseForge, Modrinth, and GitHub.

After publishing, the action prepares the next development version and archives the new notes under the released heading. It runs the full CI suite on a temporary branch before committing the update directly to **main**, without a follow-up PR. Earlier sections stay in place without duplication. A stable promotion may have no new notes; its empty heading still marks the next stable cutoff. Concurrent main changes are never overwritten, and unpublished notes changed since the tag are preserved for manual reconciliation.

## Unreleased

## 2.0.2

- On Forge 1.12.2, switch a Market Automaton to Stall and click the open padlock to hold the first eligible villager at the center of the block. Click the closed padlock, switch to Village or break the machine to release them. Nearby players each see the villager turn toward them.
- On 1.20.1 and later, hide an automaton under the floor. It uses the nearest job site one to three blocks straight above it, even through solid blocks. An unclaimed nearer site pauses trading. Check existing village-wide machines for job sites overhead.
- The regular Villager Market now follows the 1.21.1 layout on all supported versions. Forge 1.12.2 adds a draggable offer scrollbar and shows how many of each payment item you carry beside the purchase buttons. Forge 1.20.1 uses vanilla widgets and trade arrows.
- Market Automatons now store trade XP. Use **Collect** to release the orbs at your feet. Breaking the machine drops any unclaimed XP. On Forge 1.12.2, **Show All** now sits under the profession list.
- Minecraft 1.20.1, 1.21.1 and 26.3 now use the 1.12.2 automaton layout, including the selected trade preview and a live Village or Job site indicator. Workstation binding remains automatic.
- Forge 1.12.2 now uses the newer Villager Market model, vanilla inventory slots and full-height buttons. The automaton shows icons for Similar and redstone mode.
- Villager Market and the Market Automaton now support Forge 1.20.1 and Forge 1.12.2.
- Upgrading from Villager Market 1.0.2 on Minecraft 1.12.2 keeps your placed markets and stored items. Back up your world first. Existing markets stay manual. Craft an automaton by placing a market above a hopper.
- On Forge 1.12.2, choose **Village** to trade around the nearest village or **Stall** to trade with the closest villager one to three blocks directly above the automaton. You can build a solid counter and put stands side by side.
- An empty stall waits without spending payment. A villager with locked or different offers keeps the stall. A replacement can resume the selected trade. Switch back to Village to restore your profession filter and Similar setting.
- On Minecraft 1.20.1 and later, both blocks follow the village. A villager counts while their bed, bell or job site is in that village, wherever they are standing.
- On Minecraft 1.20.1 and later, an automaton directly under a job site lists and buys only the owner's offers. It waits if nobody has claimed the site. A previous profession filter no longer hides the owner's offers.
- The market now combines both prices when a trade asks for the same item twice. Automata can buy a discounted trade even when the input slots hold less than the original price.
- Official, unmodified releases may be included in modpacks with credit and a link to the project. The new license leaves earlier MIT releases unchanged.

## 2.0.1

- The villager faces sit in the barrel instead of sticking out. The market opening is an oval. The automaton opening is an oval over a square cut, and its bottom stays solid. The nose is narrower.
- Simplified Chinese covers the Market Automaton and its window.
- The mod description mentions the Market Automaton as well as the market block.
- A Market Automaton trades on its own, at the same speed as a hopper. Choose an offer, put the payment in the two slots or let a hopper fill them, and take the result from the bottom. The choice stays when the trade locks, and you can take the payment back out of the window.
- The furnace arrow sits between the payment and the result. A button on the right side of the window chooses whether the block ignores redstone, runs only while powered, or runs only while unpowered.
- Each automaton offer shows `[max: uses left]`, or `[locked]` once none remain. That label updates while the window stays open.
- Similar is the icon beside the redstone button. It also buys other villagers' copies of the selected trade and picks the cheapest one the slots can pay.
- Simplified Chinese for the block, the creative tab, and the market window.

## 2.0.0-alpha

- Under the trades, [available / max until lock] explains the two numbers on each offer.
- Selecting an offer shows its inputs beside the buy buttons, each with how many of that item you are carrying. Those slots cannot be clicked.
- Buying updates that carried count, and how many times you can still pay.
- Experience from a purchase appears on you. It no longer drops on the villager.
- The trade list shows a scrollbar when there are more offers than fit. Drag it, or use the mouse wheel.
- The Villager Market recipe appears in the recipe book once you have planks or an emerald block.
- The Villager Market is a barrel. Each side has a villager face standing one pixel out, with the nose one pixel farther, and an emerald in the middle of the top and the bottom.
- The market window uses the vanilla inventory frame, buttons, and trade arrows.
- Place a Villager Market (planks around an emerald block) and trade with every villager within 48 blocks, 16 up and 16 down. Offers are grouped by the villager's name, or by profession. Show All lists offers you cannot pay for. Turn it off and the button reads Available, listing only offers you can pay. x1 buys once, and xN buys as many as you can pay for and the offer still has left.

## 1.0.2

- fixed #12 concurrent list CTD

## 1.0.1

- update item highlight
- fixed issues around server/client network handling

## 1.0.0

- moved to MMD servers
- jar should now be signed
