# Commands at a glance

Every command of the suite on one page. Full command tables — subcommands, arguments, tab
completion, permissions and examples — live on each module's page under [modules](modules).

Player-facing commands need no permission unless noted; `admin` nodes are op-default and can be
granted through [MaliksPerms](modules/perms.md) or any permissions plugin.

## MaliksCore ([docs](modules/core.md))

| Command | Description |
| --- | --- |
| `/maliks version` | Suite version and loaded module list (alias `/mlks`) |
| `/maliks modules` | Which modules are loaded, their versions and services |
| `/maliks doctor` | Storage, Java, Folia and TPS diagnostics |
| `/maliks reload` | Reload Core config and messages · `maliks.core.admin` |

## MaliksEco ([docs](modules/eco.md))

| Command | Description |
| --- | --- |
| `/balance [player]` | Show your or another player's balance |
| `/pay <player> <amount>` | Transfer money |
| `/baltop` | Top balances |
| `/eco <give\|take\|set\|history> ...` | Administration · `maliks.eco.admin` |

## MaliksRewards ([docs](modules/rewards.md))

| Command | Description |
| --- | --- |
| `/rewards` | Chest menu of daily, condition and quest rewards |
| `/redeem <code>` | Redeem a code |
| `/rewardsadmin <grant\|revoke\|reset\|reload> ...` | Administration · `maliks.rewards.admin` |

## MaliksPerms ([docs](modules/perms.md))

| Command | Description |
| --- | --- |
| `/perms user <player> ...` | User nodes, groups and info (alias `/mlksperms`) |
| `/perms group <group> ...` | Group nodes, inheritance, prefix/suffix |
| `/perms track ...` | Promote/demote through ordered group tracks |
| `/perms import luckperms` | One-command LuckPerms import |
| `/perms reload` | Reload config, messages and snapshot · `maliks.perms.admin` |

## MaliksTeleport ([docs](modules/teleport.md))

| Command | Description |
| --- | --- |
| `/sethome [name]` · `/home [name]` · `/delhome <name>` | Personal homes |
| `/homes` | Homes chest menu |
| `/warp [name]` · `/warps` | Public warps and filtered menu |
| `/tpa` · `/tpahere` · `/tpaccept` · `/tpdeny` | Teleport requests |
| `/spawn` | World spawn with fallback |
| `/rtp` | Safe random teleport |
| `/warpadmin ...` · `/spawnadmin ...` | Administration · `maliks.teleport.admin` |

## MaliksKits ([docs](modules/kits.md))

| Command | Description |
| --- | --- |
| `/kit [name]` | List kits or claim one |
| `/kits` | Preview chest menu |
| `/kitadmin reset <player> [kit]` | Reset cooldowns and one-time claims · `maliks.kits.admin` |

## MaliksAudit ([docs](modules/audit.md))

| Command | Description |
| --- | --- |
| `/audit <player> [type] [limit]` | Search player history |
| `/audit block <x> <y> <z>` | Block change history at a position |
| `/auditadmin purge [days]` · `/auditadmin reload` | Retention and reload · `maliks.audit.admin` |

## MaliksTab ([docs](modules/tab.md))

| Command | Description |
| --- | --- |
| `/tab reload` | Reload config and refresh every tab list · `maliks.tab.admin` |

## MaliksShop ([docs](modules/shop.md))

| Command | Description |
| --- | --- |
| `/shop [category\|sell]` | Browse, buy and sell |
| `/shopadmin reload\|reset\|prices reset` | Reload, reset limits, reset market · `maliks.shop.admin` |

## MaliksNpc ([docs](modules/npc.md))

| Command | Description |
| --- | --- |
| `/npc create <id> \| remove <id> \| move <id> \| setname <id> ...` | NPC management · `maliks.npc.admin` |
| `/npc skin <id> [player] \| action <id> ... \| list \| reload` | Skins, click actions, listing |

## MaliksStats ([docs](modules/stats.md))

| Command | Description |
| --- | --- |
| `/stats [player] [period]` | Own (or other) counter overview · `maliks.stats.other` |
| `/stats top <counter> [period] [limit]` | Leaderboard for one counter |
| `/statsadmin reload \| wipe <player> [counter\|all] \| counters` | Admin tools · `maliks.stats.admin` |

## MaliksChat ([docs](modules/chat.md))

| Command | Description |
| --- | --- |
| `/chat <channel>` | Join a channel · `maliks.chat.channel.<name>` |
| `/chat list` | List channels with join state |
| `/chat reload` | Reload config and messages · `maliks.chat.admin` |

## MaliksScoreboard ([docs](modules/scoreboard.md))

| Command | Description |
| --- | --- |
| `/scoreboard [toggle]` | Hide or show the sidebar · `maliks.scoreboard.use` |
| `/scoreboard slots` | Report the active layout, line count and refresh rate |
| `/scoreboard reload` | Reload config and messages · `maliks.scoreboard.admin` |

## MaliksAFK ([docs](modules/afk.md))

| Command | Description |
| --- | --- |
| `/afk` | Toggle your away state |
| `/afk reload` | Reload config and messages · `maliks.afk.admin` |

## MaliksJobs ([docs](modules/jobs.md))

| Command | Description |
| --- | --- |
| `/jobs` / `/jobs browse` | Open the job browser menu |
| `/jobs info [job]` | Job details menu for your job or the given one |
| `/jobs select <job>` | Join a job |
| `/jobs leave` | Leave your current job |
| `/jobs top <job> [limit]` | Leaderboard for a job |
| `/jobs cheat <player> <job> <xp>` | Set job XP · `maliks.jobs.admin` |
| `/jobs reload` | Reload config and messages · `maliks.jobs.admin` |

## MaliksMail ([docs](modules/mail.md))

| Command | Description |
| --- | --- |
| `/mail send <player> <text>` | Send a message to any player, online or not |
| `/mail money <player> <amount>` | Send money that the recipient claims on first read |
| `/mail read [page]` | List your inbox |
| `/mail open <id>` | Open one message and claim any money it carries |
| `/mail delete <id>` | Delete one message |
| `/mail clear` | Delete the whole inbox |
| `/mail reload` | Reload config and messages · `maliks.mail.admin` |

## MaliksAuction ([docs](modules/auction.md))

| Command | Description |
| --- | --- |
| `/ah browse [page]` | Open the market menu with the listed items |
| `/ah sell <price> [bin\|10m\|2h\|3d]` | List the held item for buy-now or a timed auction |
| `/ah collect` | Take out purchased, cancelled and unsold items |
| `/ah cancel <id>` | Cancel your own listing; escrowed bids are refunded |
| `/ah remove <id>` | Take down any active listing (bidder refunded, seller collects) · `maliks.auction.admin` |
| `/ah inspect <id>` | Show seller, mode, prices, leader and status of any listing |
| `/ah reload` | Reload config and messages · `maliks.auction.admin` |

## MaliksBackpack ([docs](modules/backpack.md))

| Command | Description |
| --- | --- |
| `/backpack` | Open the `default` backpack |
| `/backpack list` | List the backpacks you can open |
| `/backpack <name>` | Open one specific backpack |
| `/backpack ender` | Open the vanilla ender chest |
| `/backpack reload` | Reload config and messages · `maliks.backpack.admin` |

## MaliksBridge ([docs](modules/bridge.md))

| Command | Description |
| --- | --- |
| `/bridge status` | DiscordSRV wiring and feed toggles · `maliks.bridge.admin` |
| `/bridge test [text]` | Send a test line to Discord |
| `/bridge reload` | Reload config and re-pick the forwarder |

## MaliksModeration ([docs](modules/moderation.md))

| Command | Description |
| --- | --- |
| `/ban` · `/tempban` · `/unban` | Bans |
| `/mute` · `/tempmute` · `/unmute` | Mutes |
| `/kick` · `/warn` · `/warnings` | Kicks and warnings |
| `/history <player>` | Punishment history |
| `/mod reload` | Reload config · `maliks.moderation.admin` |

## MaliksOpt ([docs](modules/opt.md))

| Command | Description |
| --- | --- |
| `/opt status` | Entity caps and diagnostics overview |
| `/opt chunks [world]` | Per-chunk entity counts |
| `/opt reload` | Reload config · `maliks.opt.admin` |

## MaliksAC ([docs](modules/ac.md))

| Command | Description |
| --- | --- |
| `/ac status` | Enabled checks and violation summary |
| `/ac violations [player]` | Violation history |
| `/ac reset [player]` | Clear violations · `maliks.ac.admin` |
| `/ac alerts` | Toggle your own staff alerts |
| `/ac reload` | Reload config · `maliks.ac.admin` |
