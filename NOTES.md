## ASSUMPTION

There was issues on the API user scope verification. We didn't check if the token contain the same establishment than the request (X-ESTABLISHMENT-ID). I've corrected that. I have assumed that the esablishment in token is always right.

I decided that all errors to reach an establishments that is not ours should be 404, not showing that it exists outside our reach.

### US-001 plan-cleaning:
cannot plan a task for past date (to be decided with PO)
task can only be assign in TO-DO (no reassign in other statuses). Need to be decided with PO because that can open some issues if we didn't assign a task correctly and it's already past.

### US-002 list-tasks:
I've decided to add pagination to avoid retrieving too much data. I've put max at 100. Need to be decided with PO
Staff and manager see the same list. Can be an issue. Should staff only see it's task ?

Issues seen: room are sorted by name (A10 come before A2). How the sort should be handled? By ID? by text but with Number sort?

### US-003 Do the cleaning
An overdue task can be started, not a future one. Allowing us to close overdue task. Do we want to start future task? to be seen with PO.
A task have no history of who has changed the status. Is it needed ?


## API

New API endpoint:

POST /api/tasks
    feature/001-plan-cleaning
    create task

GET /api/tasks/{id}
	feature/001-plan-cleaning
    retrieve a task by ID

PUT /api/tasks/{id}/assignee
	feature/001-plan-cleaning
    Assign someone to a task

GET /api/tasks
	feature/002-list-tasks
    List task with pagination

POST /api/tasks/{id}/start
	feature/003-task-status
    Start a task (put it in-progress)

POST /api/tasks/{id}/complete
	feature/003-task-status
    complete a task (put in done)

## Technical choices

On the task list, I've decided to go through a pagination. limited to 100. this can be tweaked, sort can be tweaked as well based on what a front would need. I've decided to sort it by date then statuses by default.

I didn't decide to enforce business rules in database. I could have enforce the fact that you cannot assign someone to a task if it's not from it's establishment, but it's only done in the code.

For git, I decide to enforce a git branching strategy with "chore/" "fix/" and "feature/" with the feature number (001, 002, 003) and light description of the story.

For commit, I prefer simpler, human readable commit message. I should have referenced the story in the commit message as well with commit message starting with: [US-001] or something similar.


### US-002 list-task
We serialize the pagination before sending it. Allowing us to be assured that we do not send internal database informations.


## AI USAGE

I've used github copilot with openspec. It was not the best choice because it take me too long to correct openspec. Retroactively, for such light task, I would have done it manually.
Nonetheless, I've used AI to develop, I've reviewed (IA as well) and corrected manually when it does not meet my expectations.

First I used AI to analyse the project (it showed me the issue with the authentication).
Then I started to add all skill and openspec setup.
Then I started developing with Openspec and github copilot

## TO DO

Need to completely finish story: do the cleaning
    I didn't had time to entierly finish the story, so I push it to show the work. I would not have done that in a work setup.
    What to finish:
        Removing of "version".

Last story of handover accomodation to MSQ.
Proper way of Exception handling
History of task changes.


## PERSONAL NOTE

I really enjoy this test. It was simple enough for a two hours test, and easily understandable. With a beautiful bug for right access. I like the way it was done. Well done !

I've some feedback for me:
Lighter use of a SDD environment would allow me to be faster.
Better plan my time, I was focus on the last task, and I did not see the time flies by. So I pushed it not totally finished. I wanted to remove "version" fields from what I have done, but the test was for 2 hours and I was already past this 2 hours.

I've wrote this md files after pushing every changes on my develop branch.

I hope this would be enough, and I'll wait for our next technical discussion!

Thank you guys!
