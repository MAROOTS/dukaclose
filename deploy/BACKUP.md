# Backups

Two copies, and a check that the copy still adds up.

The server keeps seven dumps of its own: one before every deploy, and one every night at 02:15 Nairobi time. Those files die with the disk. The copy that matters is the one on your computer. `nightly.sh` pulls a fresh dump over SSH and rebuilds it in a throwaway Postgres that is not on the network. The rebuild re-checks the books: sale totals, deni, the drawer, stock against the ledger. Nothing here is a paid backup product. The tools are `pg_dump`, SSH, and Docker, which you already use.

Your computer has to be switched on. The timer catches up after you next turn it on (`Persistent=true`), but a laptop that is off for a week has a week-old copy. The server's seven dumps cover that gap only until the disk goes.

When your computer is no longer enough, Cloudflare R2's free tier is the one to use: 10 GB a month, a million writes, ten million reads, and no egress fee. A shop database stays inside that. Confirm it still says so on [the R2 pricing page](https://developers.cloudflare.com/r2/pricing/) before you count on it. Paid storage rates change in 2027; the free allowance was still listed in December 2026. Copy the same folder up with `rclone` when you want that. Do not put the dumps in a drive that syncs them into someone else's cloud on its own.

The dump contains the books, customer phone numbers, and password hashes. The directory is mode 700. Prefer a disk that is encrypted. Do not commit a dump.

## Once, on the server

Copy these into `/opt/duka`, next to `deploy.sh`, and `chmod +x` the shell scripts:

`backup.sh`, `backup-entry.sh`, `books-check.sql`, `restore-prepare.sql`, `restore-enable.sql`, `restore-lib.sh`, `restore-production.sh`, `install-backup-cron.sh`, `install-backup-key.sh`

```bash
sudo -u deploy ./install-backup-cron.sh
```

On your computer, a key that can only pull a dump:

```bash
ssh-keygen -t ed25519 -f ~/.ssh/duka_backup -C duka-backup
```

On the server, one line, the public half:

```bash
sudo ./install-backup-key.sh "ssh-ed25519 AAAA... duka-backup"
```

Re-running `server-prepare.sh` keeps that line. You can also pass the same public key as its second argument.

Accept the server into `known_hosts` once, from your computer:

```bash
ssh -i ~/.ssh/duka_backup -o IdentitiesOnly=yes deploy@YOUR_SERVER stream > /tmp/duka-try.dump
```

That file is a real dump. Check it, then delete `/tmp/duka-try.dump`.

## Once, on your computer

Docker, and this repo at `~/duka-close` (the timer uses that path; change `duka-backup.service` if you clone it somewhere else).

`~/.config/duka-backup.env`:

```
DUKA_SSH=deploy@YOUR_SERVER
DUKA_SSH_KEY=/home/you/.ssh/duka_backup
DUKA_BACKUP_DIR=/home/you/duka-backups
DUKA_KEEP=30
```

```bash
chmod 600 ~/.ssh/duka_backup ~/.config/duka-backup.env
~/duka-close/deploy/nightly.sh
```

Linux, so it runs at 03:15 even when you are logged out, as long as the machine is on:

```bash
mkdir -p ~/.config/systemd/user
cp ~/duka-close/deploy/duka-backup.service ~/duka-close/deploy/duka-backup.timer ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now duka-backup.timer
sudo loginctl enable-linger "$USER"
```

Mac, the same job in cron (the Mac has to be on, and Docker has to be running):

```
15 3 * * * $HOME/duka-close/deploy/nightly.sh >> $HOME/duka-backups/nightly.log 2>&1
```

`systemctl --user list-timers` or the log shows the result. A failed book check still keeps the dump.

## When you have to put a dump back

On the server, with the dump you trust:

```bash
./restore-production.sh --replace-live-database /path/to/duka-XXXX.dump
```

It stops the api, takes one more dump of whatever is there, loads your file into a second database, and renames that over `duka_close` only if the books balance. The old database is left as `duka_close_replaced_<time>`. Drop it once the shop has been used. If the file does not balance, the live database is not touched and the api is started again.

To check a file without touching the live database, on your computer:

```bash
./restore-drill.sh ~/duka-backups/duka-XXXX.dump
```
