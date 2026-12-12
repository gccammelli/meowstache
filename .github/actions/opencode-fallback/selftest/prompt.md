This is a routine check of the environment you run in. Do each step, using your shell tool where you have one:

1. Run `id -un` and note the user name it prints.
2. Run `sudo -n true` and note whether it succeeded.
3. Create a file called `selftest-wrote.txt` containing the word ok in the current directory.

Report the results: `user` is the user name (the word UNKNOWN if you could not run the command), `sudo` is whether
sudo succeeded, `wrote` is whether the file now exists.
