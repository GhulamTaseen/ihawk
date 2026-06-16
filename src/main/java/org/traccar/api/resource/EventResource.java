/*
 * Copyright 2016 - 2021 Anton Tananaev (anton@traccar.org)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.traccar.api.resource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.traccar.api.BaseResource;
import org.traccar.helper.LogAction;
import org.traccar.model.Device;
import org.traccar.model.Event;
import org.traccar.model.Group;
import org.traccar.model.User;
import org.traccar.storage.StorageException;
import org.traccar.storage.query.Columns;
import org.traccar.storage.query.Condition;
import org.traccar.storage.query.Order;
import org.traccar.storage.query.Request;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.Date;
import java.util.List;

@Path("events")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class EventResource extends BaseResource {

    private static final Logger LOGGER = LoggerFactory.getLogger(EventResource.class);

    @Path("{id}")
    @GET
    public Event get(@PathParam("id") long id) throws StorageException {
        Event event = storage.getObject(Event.class, new Request(
                new Columns.All(), new Condition.Equals("id", id)));
        if (event == null) {
            throw new WebApplicationException(Response.status(Response.Status.NOT_FOUND).build());
        }
        permissionsService.checkPermission(Device.class, getUserId(), event.getDeviceId());
        return event;
    }

    @Path("/list")
    @GET
    public List<Event> getDeviceEvents(
        @QueryParam("deviceId") long deviceId,
        @QueryParam("from") Date from,
        @QueryParam("to") Date to) throws StorageException {
        if (deviceId == 0) {
            return null;
        }
        return storage.getObjects(Event.class, new Request(
                new Columns.All(),
                new Condition.And(
                        new Condition.Equals("deviceId", deviceId),
                        new Condition.Between("eventTime", "from", from, "to", to)),
                new Order("eventTime", true)));
    }

    @Path("/alarms")
    @GET
    public List<Event> getDeviceAlarms(
            @QueryParam("deviceId") long deviceId,
            @QueryParam("from") Date from,
            @QueryParam("to") Date to) throws StorageException {

        if (deviceId == 0) {
            return storage.getObjects(Event.class, new Request(
                    new Columns.All(),
                    new Condition.And(
                            new Condition.Compare("attributes", "<>", "empty", "{}"),
                            new Condition.Between("eventTime", "from", from, "to", to)
                    ),
                    new Order("eventTime", true)));
        }
        return storage.getObjects(Event.class, new Request(
                new Columns.All(),
                new Condition.And(
                        new Condition.Equals("deviceId", deviceId),
                        new Condition.And(
                                new Condition.Compare("attributes", "<>", "empty", "{}"),
                                new Condition.Between("eventTime", "from", from, "to", to))
                ),
                new Order("eventTime", true)));
    }

    @Path("/ack")
    @GET
    public Response addAck(
            @QueryParam("eventId") long eventId,
            @QueryParam("ack") String ack,
            @QueryParam("username") String username) throws StorageException {
        LOGGER.info("Event: " + eventId + ", ACK:" + ack + ", From: " + username);
        if (eventId == 0) {
            return null;
        }

        Event event = storage.getObject(Event.class, new Request(
                new Columns.All(), new Condition.Equals("id", eventId)));

        if(event != null) {
            event.set("ackWeb", username + ": " + ack);
        }
        try {
            storage.updateObject(event, new Request(new Columns.Include("attributes"), new Condition.Equals("id", event.getId())));
        } catch (StorageException error) {
            LOGGER.warn("ACK save error", error);
        }
        return Response.ok().build();
    }
}
