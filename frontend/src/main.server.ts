import { ApplicationRef } from '@angular/core';
import { BootstrapContext, bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from './app/app.component';
import { config } from './app/app.config.server';

// Used only at build time, to pre-render the public pages (see "prerender" in angular.json).
// The context carries the server platform; without it Angular falls back to a browser platform and fails.
const bootstrap = (context?: BootstrapContext): Promise<ApplicationRef> => bootstrapApplication(AppComponent, config, context);

export default bootstrap;
