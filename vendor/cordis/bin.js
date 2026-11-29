#!/usr/bin/env node

import { Context } from '@deepersonal/cordis'
import { pathToFileURL } from 'node:url'
import Loader from '@deepersonal/cordis-plugin-loader'

const ctx = new Context()
ctx.baseUrl = pathToFileURL(process.cwd()).href + '/'

await ctx.plugin(Loader)
await ctx.loader.create({
  name: '@deepersonal/cordis-plugin-include',
  config: {
    path: './deepersonal.yml',
  },
})
